package com.boreymongkul.checkin;

import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * The PIN is checked once, at sign-in. After that the phone holds a random token, so the PIN never stays on the phone.
 * In Code.gs: getStaff() and checkStaffPin_().
 */
@Component
class StaffSignIn {
  private static final Duration SESSION = Duration.ofHours(12);
  private static final SecureRandom RANDOM = new SecureRandom();

  /** pin = the PIN that was checked, or null when sign-in did not ask for one. */
  private record Session(String staffId, String pin, Instant until) {}

  private final SettingsRepository settings;
  private final TryLimiter tries;
  private final Map<String, Session> sessions = new ConcurrentHashMap<>();

  StaffSignIn(SettingsRepository settings, TryLimiter tries) {
    this.settings = settings;
    this.tries = tries;
  }

  String signIn(Company company, String idOrName, String pin) {
    Staff s = check(company, idOrName, pin);
    byte[] random = new byte[32];
    RANDOM.nextBytes(random);
    String token = HexFormat.of().formatHex(random);
    sessions.values().removeIf(x -> x.until().isBefore(Instant.now()));
    sessions.put(token, new Session(s.id(), settings.loginPin() ? s.pin() : null, Instant.now().plus(SESSION)));
    return token;
  }

  void signOut(String token) {
    if (token != null) sessions.remove(token);
  }

  /** Who is calling? Every use makes the session last 12 hours more. A new PIN from HR ends the old sessions. */
  Staff session(Company company, String token) {
    Session x = token == null ? null : sessions.get(token);
    Staff s = x == null || x.until().isBefore(Instant.now()) ? null : company.find(x.staffId());
    if (s == null || !s.id().equals(x.staffId()) || !s.active() || (settings.loginPin() && !s.pin().equals(x.pin()))) {
      signOut(token);
      throw new RuleException(UNAUTHORIZED, "សូមចូលម្តងទៀត (ចូលលើកមុនអស់ពេល)");
    }
    sessions.replace(token, x, new Session(x.staffId(), x.pin(), Instant.now().plus(SESSION)));
    return s;
  }

  private Staff check(Company company, String idOrName, String pin) {
    Staff s = company.find(idOrName);
    if (s == null) {
      throw new RuleException(NOT_FOUND, "រកមិនឃើញ \"" + Text.text(idOrName) + "\" ទេ។ សូមពិនិត្យ Staff ID ឬឈ្មោះក្នុង tab Staff");
    }
    if (!s.active()) throw new RuleException(FORBIDDEN, "គណនី " + s.id() + " មិនសកម្មទេ។ សូមទាក់ទង HR");
    if (settings.loginPin()) checkPin(s, pin, "HR មិនទាន់កំណត់ PIN ឲ្យអ្នកទេ។ សូមទាក់ទង HR");
    return s;
  }

  /** Payslips always need the PIN, also when sign-in does not. */
  Staff checkForPayslip(Company company, String idOrName, String pin) {
    Staff s = company.find(idOrName);
    if (s == null) throw new RuleException(NOT_FOUND, "រកមិនឃើញ Staff ID");
    checkPin(s, pin, "HR មិនទាន់កំណត់ PIN Payslip ឲ្យអ្នកទេ");
    return s;
  }

  private void checkPin(Staff s, String pin, String noPinMessage) {
    boolean ok = tries.check("staff " + s.id(), "វាយ PIN ខុសច្រើនដងពេក។ សូមរង់ចាំ 15 នាទី", () -> {
      if (s.pin().isEmpty()) throw new RuleException(FORBIDDEN, noPinMessage);
      return MessageDigest.isEqual(s.pin().getBytes(StandardCharsets.UTF_8), Text.clean(pin).getBytes(StandardCharsets.UTF_8));
    });
    if (!ok) throw new RuleException(UNAUTHORIZED, "PIN មិនត្រឹមត្រូវ");
  }
}
