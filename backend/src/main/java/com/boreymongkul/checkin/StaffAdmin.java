package com.boreymongkul.checkin;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** The staff list, adding people and changing them. In Code.gs: adminStaffList() and adminSaveStaff(). */
@Service
class StaffAdmin {
  /** The form. A field that is missing keeps the saved value; for photos, empty means delete. */
  record Form(String id, String name, String email, String al, String role, String phone, String probationEnd, String photo, String birthday,
      String joinDate, String branch, String salary, String dependents, String payPin, String gender, String marital, String dept, String idCard,
      String nssfNo, String status, String idPhoto, String nssfPhoto, String access, String dayOff) {}

  record Row(String id, String name, String email, String al, String role, String phone, String probationEnd, String photo, String birthday,
      String joinDate, String branch, String salary, String dependents, String payPin, String gender, String marital, String dept, String idCard,
      String nssfNo, String status, String idPhoto, String nssfPhoto, boolean isManager, String access, int dayOff, boolean onProbation, double left) {}

  record Saved(String id, String name, boolean added, String payPin, String adminUser, String adminPw) {}

  private static final SecureRandom RANDOM = new SecureRandom();

  private final StaffRepository staff;
  private final CompanyLoader companies;
  private final SettingsRepository settings;
  private final PhotoStore photos;
  private final AdminAccounts accounts;
  private final WriteLock lock;

  StaffAdmin(StaffRepository staff, CompanyLoader companies, SettingsRepository settings, PhotoStore photos, AdminAccounts accounts, WriteLock lock) {
    this.staff = staff;
    this.companies = companies;
    this.settings = settings;
    this.photos = photos;
    this.accounts = accounts;
    this.lock = lock;
  }

  List<Row> list() {
    var company = companies.load();
    var pictures = staff.photos();
    return company.staff.stream().map(s -> new Row(s.id(), s.name(), s.email(), Text.number(s.annualLeaveDays()), s.role(), s.phone(),
        Text.text(s.probationEnd()), pictures.getOrDefault(s.id(), ""), Text.text(s.birthday()), Text.text(s.joinDate()), s.branch(),
        Text.number(s.salary()), Text.text(s.dependents()), s.pin(), s.gender(), s.marital(), s.dept(), s.idCard(), s.nssfNo(),
        s.active() ? "Active" : "Inactive", photos.link(s.idPhoto()), photos.link(s.nssfPhoto()), s.access() == Access.MANAGER, s.access().code,
        s.dayOff() == null ? 0 : s.dayOff(), s.onProbation(company.today), company.balance(s, company.today.getYear()).left())).toList();
  }

  /** @param oldIdText the person to change, or empty to add someone new */
  Saved save(AdminUser me, Form f, String oldIdText) {
    String id = Text.clean(f.id()).toUpperCase(java.util.Locale.ROOT), name = Text.clean(f.name());
    if (id.isEmpty()) throw new RuleException("សូមបញ្ចូល Staff ID");
    if (name.isEmpty()) throw new RuleException("សូមបញ្ចូលឈ្មោះ");
    String email = Text.clean(f.email());
    if (!email.isEmpty() && !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new RuleException("Email មិនត្រឹមត្រូវ");
    Double al = number(Text.clean(f.al()), "ចំនួនថ្ងៃច្បាប់ AL មិនត្រឹមត្រូវ");
    LocalDate probation = Text.date(f.probationEnd(), "ថ្ងៃបញ្ចប់សាកល្បងមិនត្រឹមត្រូវ");
    LocalDate birthday = Text.date(f.birthday(), "ថ្ងៃកំណើតមិនត្រឹមត្រូវ");
    LocalDate join = Text.date(f.joinDate(), "ថ្ងៃចូលធ្វើការមិនត្រឹមត្រូវ");
    if (f.photo() != null && !f.photo().isEmpty()) {
      if (!f.photo().startsWith("data:image/jpeg;base64,") || !f.photo().substring(23).matches("[A-Za-z0-9+/=]+")) throw new RuleException("រូបមិនត្រឹមត្រូវ");
      if (f.photo().length() > 45000) throw new RuleException("រូបធំពេក");
    }
    Double salary = number(Text.clean(f.salary()).replaceAll("[$,\\s]", ""), "ប្រាក់ខែមិនត្រឹមត្រូវ");
    String deps = Text.clean(f.dependents());
    if (!deps.isEmpty() && (!deps.matches("\\d{1,2}") || Integer.parseInt(deps) > 20)) throw new RuleException("ចំនួនអ្នកនៅក្នុងបន្ទុកមិនត្រឹមត្រូវ");
    String typedPin = Text.clean(f.payPin());
    if (!typedPin.isEmpty() && !typedPin.matches("\\d{4,6}")) throw new RuleException("PIN ត្រូវជាលេខ 4-6 ខ្ទង់");
    String oldId = Text.clean(oldIdText);

    return lock.run(() -> {
      var company = companies.load();
      Staff old = oldId.isEmpty() ? null : company.staff.stream().filter(s -> Text.same(s.id(), oldId)).findFirst()
          .orElseThrow(() -> new RuleException(NOT_FOUND, "រកមិនឃើញបុគ្គលិក " + oldId));
      if (company.staff.stream().anyMatch(s -> s != old && Text.same(s.id(), id))) throw new RuleException(CONFLICT, "Staff ID \"" + id + "\" មានរួចហើយ");

      Access access = f.access() != null ? Access.of(f.access()) : old == null ? Access.STAFF : old.access();
      boolean wasAdmin = old != null && old.access() == Access.ADMIN, isAdmin = access == Access.ADMIN;
      boolean adminChanges = wasAdmin != isAdmin || (isAdmin && !Text.same(old.id(), id));
      if (adminChanges) AdminAccounts.needOwner(me); // only an owner gives or takes the Admin page

      String pin = !typedPin.isEmpty() ? typedPin
          : salary != null || settings.loginPin() ? String.valueOf(1000 + RANDOM.nextInt(9000)) : "";
      String oldPicture = old == null ? "" : staff.photo(old.id()), picture = f.photo() == null ? oldPicture : f.photo();
      UUID oldIdPhoto = old == null ? null : old.idPhoto(), oldNssfPhoto = old == null ? null : old.nssfPhoto();
      Staff s = new Staff(id, name, email, al, Text.clean(f.role()), Text.clean(f.phone()), probation, birthday, join, Text.clean(f.branch()), salary,
          f.dependents() == null ? (old == null ? null : old.dependents()) : deps.isEmpty() ? null : Integer.valueOf(deps), pin,
          Text.clean(f.gender()), Text.clean(f.marital()), Text.clean(f.dept()), Text.clean(f.idCard()), Text.clean(f.nssfNo()),
          !Text.clean(f.status()).matches("(?i)(inactive|resign).*|.*ឈប់.*"), photo(f.idPhoto(), oldIdPhoto), photo(f.nssfPhoto(), oldNssfPhoto), access,
          f.dayOff() == null ? (old == null ? null : old.dayOff()) : dayOff(f.dayOff()));
      staff.save(s, picture, old == null ? null : old.id());
      if (oldIdPhoto != null && !oldIdPhoto.equals(s.idPhoto())) photos.delete(oldIdPhoto);
      if (oldNssfPhoto != null && !oldNssfPhoto.equals(s.nssfPhoto())) photos.delete(oldNssfPhoto);

      settings.log(companies.now(), me.signature(), old == null ? "បន្ថែមបុគ្គលិក" : "កែបុគ្គលិក",
          name + " (" + id + ")" + (old == null ? "" : " · " + changes(old, s, !oldPicture.equals(picture))));
      String password = adminChanges ? accounts.linkStaff(me, old == null ? id : old.id(), s, isAdmin) : "";
      return new Saved(id, name, old == null, pin, isAdmin ? AdminAccounts.username(id) : "", password);
    });
  }

  private static Double number(String text, String message) {
    if (text.isEmpty()) return null;
    if (!text.matches("\\d{1,9}(\\.\\d*)?|\\.\\d+")) throw new RuleException(message);
    return Double.valueOf(text);
  }

  private static Integer dayOff(String text) {
    String t = Text.clean(text);
    return t.matches("[1-7]") ? Integer.valueOf(t) : null;
  }

  private UUID photo(String sent, UUID old) {
    if (sent == null) return old;
    return sent.isEmpty() ? null : photos.save(sent);
  }

  /** Which fields changed. Salary and access show old and new; a PIN never shows. In Code.gs: staffDiff_(). */
  private static String changes(Staff a, Staff b, boolean picture) {
    List<String> out = new ArrayList<>();
    changed(out, "Staff ID", a.id(), b.id());
    changed(out, "ឈ្មោះ", a.name(), b.name());
    changed(out, "Email", a.email(), b.email());
    changed(out, "ច្បាប់ AL", a.annualLeaveDays(), b.annualLeaveDays());
    changed(out, "តួនាទី", a.role(), b.role());
    changed(out, "ទូរស័ព្ទ", a.phone(), b.phone());
    changed(out, "ថ្ងៃសាកល្បង", a.probationEnd(), b.probationEnd());
    if (picture) out.add("រូប");
    changed(out, "ថ្ងៃកំណើត", a.birthday(), b.birthday());
    changed(out, "ថ្ងៃចូលធ្វើការ", a.joinDate(), b.joinDate());
    changed(out, "គម្រោង", a.branch(), b.branch());
    fromTo(out, "ប្រាក់ខែ", Text.number(a.salary()), Text.number(b.salary()));
    changed(out, "អ្នកក្នុងបន្ទុក", a.dependents(), b.dependents());
    changed(out, "PIN", a.pin(), b.pin());
    changed(out, "ភេទ", a.gender(), b.gender());
    changed(out, "ស្ថានភាពគ្រួសារ", a.marital(), b.marital());
    changed(out, "ផ្នែក", a.dept(), b.dept());
    changed(out, "លេខអត្តសញ្ញាណប័ណ្ណ", a.idCard(), b.idCard());
    changed(out, "លេខ NSSF", a.nssfNo(), b.nssfNo());
    changed(out, "Active/Inactive", a.active(), b.active());
    changed(out, "រូបអត្តសញ្ញាណប័ណ្ណ", a.idPhoto(), b.idPhoto());
    changed(out, "រូប NSSF", a.nssfPhoto(), b.nssfPhoto());
    fromTo(out, "សិទ្ធិ", a.access().code, b.access().code);
    changed(out, "ថ្ងៃឈប់", a.dayOff(), b.dayOff());
    return out.isEmpty() ? "មិនមានអ្វីប្តូរ" : String.join(", ", out);
  }

  private static void changed(List<String> out, String label, Object a, Object b) {
    if (!java.util.Objects.equals(a, b)) out.add(label);
  }

  private static void fromTo(List<String> out, String label, String a, String b) {
    if (!a.equals(b)) out.add(label + ": " + (a.isEmpty() ? "-" : a) + " → " + (b.isEmpty() ? "-" : b));
  }
}
