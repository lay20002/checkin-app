package com.boreymongkul.checkin;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Service;

/** Admin accounts: sign-in, adding, approving, passwords. In Code.gs: adminSignIn() to linkStaffAdmin_(). */
@Service
@Order(1)
class AdminAccounts implements ApplicationRunner {
  record Token(String token) {}

  record ActionResult(boolean ok, String tempPassword) {}

  record Listed(String username, String name, String role, String status, String created, String last, boolean me) {}

  private record Session(String username, Instant until) {}

  private static final Duration SESSION = Duration.ofHours(6);
  private static final SecureRandom RANDOM = new SecureRandom();

  private final PasswordEncoder encoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
  private final Map<String, Session> sessions = new ConcurrentHashMap<>();
  private final AdminUserRepository users;
  private final SettingsRepository settings;
  private final CompanyLoader companies;
  private final CompanyRules rules;
  private final TryLimiter tries;
  private final WriteLock lock;

  AdminAccounts(AdminUserRepository users, SettingsRepository settings, CompanyLoader companies, CompanyRules rules, TryLimiter tries, WriteLock lock) {
    this.users = users;
    this.settings = settings;
    this.companies = companies;
    this.rules = rules;
    this.tries = tries;
    this.lock = lock;
  }

  /** At start: makes the first account, or resets a forgotten owner password. See application.yml. */
  @Override
  public void run(ApplicationArguments args) {
    var log = LoggerFactory.getLogger(AdminAccounts.class);
    lock.run(() -> {
      var admin = users.find("admin");
      if (!rules.adminResetPassword().isBlank()) {
        AdminUser reset = account("admin", admin.map(AdminUser::name).orElse("Admin"), rules.adminResetPassword().strip(), "owner", "active", true, null);
        if (admin.isPresent()) users.update(reset); else users.add(reset);
        log.warn("The password of \"admin\" was reset from ADMIN_RESET_PASSWORD. Remove that setting now.");
      } else if (users.all().isEmpty()) {
        boolean given = !rules.adminFirstPassword().isBlank();
        String password = given ? rules.adminFirstPassword().strip() : temporaryPassword();
        users.add(account("admin", "Admin", password, "owner", "active", true, null));
        log.warn("First Admin account: username admin, password {}", given ? "from ADMIN_FIRST_PASSWORD" : password);
      }
      return true;
    });
  }

  AdminUser account(String username, String name, String password, String role, String status, boolean mustChange, String staffId) {
    return new AdminUser(username, name, encoder.encode(password), role, status, mustChange, companies.now(), null, staffId);
  }

  static String temporaryPassword() {
    return (100000 + RANDOM.nextInt(900000)) + "bm";
  }

  static String username(String typed) {
    return Text.clean(typed).toLowerCase(Locale.ROOT);
  }

  // ---------- signing in ----------
  Token signIn(String typedName, String password) {
    String username = username(typedName);
    if (username.isEmpty() || Text.text(password).isEmpty()) throw new RuleException("សូមបញ្ចូលឈ្មោះអ្នកប្រើ និងពាក្យសម្ងាត់");
    var found = users.find(username);
    boolean right = tries.check("admin " + username, "វាយខុសច្រើនដងពេក។ សូមរង់ចាំ ១៥ នាទី",
        () -> found.isPresent() && encoder.matches(password, found.get().passwordHash()));
    if (!right) throw new RuleException(UNAUTHORIZED, "ឈ្មោះអ្នកប្រើ ឬពាក្យសម្ងាត់ មិនត្រឹមត្រូវ");
    if (found.get().status().equals("pending")) throw new RuleException(FORBIDDEN, "គណនីនេះកំពុងរង់ចាំ Admin ធំ អនុញ្ញាត");
    if (!found.get().active()) throw new RuleException(FORBIDDEN, "គណនីនេះត្រូវបានបិទ។ សូមទាក់ទង Admin ធំ");
    byte[] random = new byte[32];
    RANDOM.nextBytes(random);
    String token = HexFormat.of().formatHex(random);
    sessions.values().removeIf(s -> s.until().isBefore(Instant.now()));
    sessions.put(token, new Session(username, Instant.now().plus(SESSION)));
    users.signedIn(username, companies.now());
    return new Token(token);
  }

  /** Who is calling? Every use makes the session last 6 hours more. */
  AdminUser session(String token) {
    Session s = token == null ? null : sessions.get(token);
    if (s == null || s.until().isBefore(Instant.now())) {
      if (s != null) sessions.remove(token);
      throw new RuleException(UNAUTHORIZED, "សូមចូលម្តងទៀត (ចូលលើកមុនអស់ពេល)");
    }
    var user = users.find(s.username()).filter(AdminUser::active);
    if (user.isEmpty()) {
      sessions.remove(token);
      throw new RuleException(UNAUTHORIZED, "គណនីនេះមិនទាន់ ឬលែងសកម្ម។ សូមចូលម្តងទៀត");
    }
    sessions.replace(token, s, new Session(s.username(), Instant.now().plus(SESSION)));
    return user.get();
  }

  static void needOwner(AdminUser me) {
    if (!me.owner()) throw new RuleException(FORBIDDEN, "មានតែ Admin ធំ (Owner) ទេ ដែលអាចធ្វើបាន");
  }

  void signOut(String token) {
    sessions.remove(token);
  }

  private void endSessions(String username) {
    sessions.values().removeIf(s -> s.username().equals(username));
  }

  // ---------- new accounts ----------
  private static void checkPassword(String password) {
    if (Text.text(password).length() < 6) throw new RuleException("ពាក្យសម្ងាត់ ត្រូវមានយ៉ាងហោចណាស់ ៦ តួ");
  }

  private static String checkName(String username, String name) {
    if (!username.matches("[a-z0-9][a-z0-9._-]{2,29}")) {
      throw new RuleException("ឈ្មោះអ្នកប្រើ ត្រូវជាអក្សរឡាតាំង ឬលេខ ៣–៣០ តួ (ឧ. dara.hr)");
    }
    String clean = Text.clean(name);
    if (clean.isEmpty()) throw new RuleException("សូមបញ្ចូលឈ្មោះពេញ");
    return clean.length() > 60 ? clean.substring(0, 60) : clean;
  }

  private void add(AdminUser a) {
    if (users.find(a.username()).isPresent()) throw new RuleException(CONFLICT, "ឈ្មោះអ្នកប្រើ \"" + a.username() + "\" មានរួចហើយ");
    users.add(a);
  }

  String create(AdminUser me, String typedName, String fullName, String password, String role) {
    needOwner(me);
    String username = username(typedName), name = checkName(username, fullName);
    checkPassword(password);
    return lock.run(() -> {
      add(account(username, name, password, "owner".equals(role) ? "owner" : "admin", "active", true, null));
      settings.log(companies.now(), me.signature(), "បង្កើតគណនី Admin", "@" + username + " · " + ("owner".equals(role) ? "owner" : "admin"));
      return username;
    });
  }

  // ---------- changing accounts ----------
  void changePassword(AdminUser me, String oldPassword, String newPassword) {
    checkPassword(newPassword);
    boolean right = tries.check("admin " + me.username(), "វាយខុសច្រើនដងពេក។ សូមរង់ចាំ ១៥ នាទី",
        () -> encoder.matches(Text.text(oldPassword), me.passwordHash()));
    if (!right) throw new RuleException(FORBIDDEN, "ពាក្យសម្ងាត់ចាស់ មិនត្រឹមត្រូវ");
    if (newPassword.equals(oldPassword)) throw new RuleException("ពាក្យសម្ងាត់ថ្មី ដូចចាស់");
    lock.run(() -> {
      users.update(withPassword(me, newPassword, false));
      settings.log(companies.now(), me.signature(), "ប្តូរពាក្យសម្ងាត់ខ្លួនឯង", "");
      return true;
    });
  }

  private AdminUser withPassword(AdminUser a, String password, boolean mustChange) {
    return new AdminUser(a.username(), a.name(), encoder.encode(password), a.role(), a.status(), mustChange, a.createdAt(), a.lastLogin(), a.staffId());
  }

  private static AdminUser with(AdminUser a, String role, String status) {
    return new AdminUser(a.username(), a.name(), a.passwordHash(), role, status, a.mustChange(), a.createdAt(), a.lastLogin(), a.staffId());
  }

  List<Listed> list(AdminUser me) {
    needOwner(me);
    return users.all().stream().map(a -> new Listed(a.username(), a.name(), a.role(), a.status(), Text.stamp(a.createdAt()), Text.stamp(a.lastLogin()),
        a.username().equals(me.username()))).toList();
  }

  long waiting(AdminUser me) {
    return me.owner() ? users.all().stream().filter(a -> a.status().equals("pending")).count() : 0;
  }

  /** approve, disable, delete, reset, owner or admin */
  ActionResult act(AdminUser me, String typedName, String action) {
    needOwner(me);
    String username = username(typedName);
    return lock.run(() -> {
      AdminUser a = users.find(username).orElseThrow(() -> new RuleException(NOT_FOUND, "រកមិនឃើញគណនី " + username));
      if (username.equals(me.username()) && List.of("disable", "delete", "admin").contains(Text.text(action))) {
        throw new RuleException("មិនអាចធ្វើលើគណនីខ្លួនឯងបានទេ");
      }
      String temporary = null, label;
      switch (Text.text(action)) {
        case "approve" -> { users.update(with(a, a.role(), "active")); label = "អនុញ្ញាតគណនី"; }
        case "disable" -> { users.update(with(a, a.role(), "disabled")); label = "បិទគណនី"; }
        case "delete" -> { users.delete(username); label = "លុបគណនី"; }
        case "owner" -> { users.update(with(a, "owner", a.status())); label = "ធ្វើជា Admin ធំ"; }
        case "admin" -> { users.update(with(a, "admin", a.status())); label = "ធ្វើជា Admin ធម្មតា"; }
        case "reset" -> {
          temporary = temporaryPassword();
          users.update(withPassword(a, temporary, true));
          label = "Reset ពាក្យសម្ងាត់";
        }
        default -> throw new RuleException("មិនស្គាល់សកម្មភាព");
      }
      if (!username.equals(me.username()) && List.of("disable", "delete", "reset").contains(action)) endSessions(username);
      settings.log(companies.now(), me.signature(), label, "@" + username);
      return new ActionResult(true, temporary);
    });
  }

  /**
   * Gives or takes the Admin page from a staff member. The username is the Staff ID.
   * Call it inside the write lock. Returns a temporary password when an account was made, else empty.
   */
  String linkStaff(AdminUser me, String oldId, Staff s, boolean admin) {
    String oldName = username(oldId), username = username(s.id());
    var old = users.find(oldName);
    if (!oldName.equals(username) && old.isPresent() && old.get().staffId() != null) {
      if (users.find(username).isPresent()) throw new RuleException(CONFLICT, "ឈ្មោះអ្នកប្រើ \"" + username + "\" មានរួចហើយ");
      users.rename(oldName, username);
      endSessions(oldName);
    }
    AdminUser a = users.find(username).orElse(null);
    if (admin) {
      if (a != null && a.owner()) return "";
      boolean ready = a != null && a.staffId() != null && a.active();
      String password = ready ? "" : temporaryPassword();
      AdminUser now = new AdminUser(username, s.name(), ready ? a.passwordHash() : encoder.encode(password), "admin", "active",
          ready ? a.mustChange() : true, a == null ? companies.now() : a.createdAt(), a == null ? null : a.lastLogin(), s.id());
      if (a == null) users.add(now); else users.update(now);
      if (!ready) endSessions(username);
      return password;
    }
    if (a != null && a.staffId() != null && !username.equals(me.username()) && !a.owner()) {
      users.update(with(a, a.role(), "disabled"));
      endSessions(username);
    }
    return "";
  }
}
