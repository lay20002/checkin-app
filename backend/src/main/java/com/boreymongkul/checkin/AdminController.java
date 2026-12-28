package com.boreymongkul.checkin;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** What the Admin page calls. AdminGate checks the session before any of these run, except sign-in. */
@RestController
@RequestMapping("/api/admin")
class AdminController {
  record SignIn(String username, String password) {}


  record NewUser(String username, String name, String password, String role) {}

  record Username(String username) {}

  record Passwords(String oldPassword, String newPassword) {}

  record Action(String action) {}

  record Answer(String message) {}

  record Me(String username, String name, String role, boolean mustChange, long pendingUsers) {}

  record Info(String company, String companyEn, String sheetUrl, YearMonth month, LocalDate today, boolean loginPin, Me user) {}

  record Switch(boolean on) {}

  record Count(Integer value) {}

  record Correction(LocalDate date, String staffId, String in, String out, boolean excuse, String note) {}

  record Decision(boolean approve, String note) {}

  record SetDayOff(String staffId, String date) {}

  record OfficeForm(String name, Double lat, Double lng, String radius, String oldName) {}

  record Office(String name, double lat, double lng, double radius) {}

  record StaffForm(StaffAdmin.Form staff, String oldId) {}

  record PayrollForm(String rate, List<PayrollService.Typed> inputs, boolean publish) {}

  record Change(String at, String who, String action, String detail) {}

  record Log(List<Change> list, String backup) {}

  private final CompanyRules rules;
  private final CompanyLoader companies;
  private final AdminAccounts accounts;
  private final StaffAdmin staff;
  private final AttendanceService attendance;
  private final RequestService requests;
  private final RequestLists lists;
  private final ReportService reports;
  private final PayrollService payroll;
  private final SettingsRepository settings;
  private final WriteLock lock;

  AdminController(CompanyRules rules, CompanyLoader companies, AdminAccounts accounts, StaffAdmin staff, AttendanceService attendance,
      RequestService requests, RequestLists lists, ReportService reports, PayrollService payroll, SettingsRepository settings, WriteLock lock) {
    this.rules = rules;
    this.companies = companies;
    this.accounts = accounts;
    this.staff = staff;
    this.attendance = attendance;
    this.requests = requests;
    this.lists = lists;
    this.reports = reports;
    this.payroll = payroll;
    this.settings = settings;
    this.lock = lock;
  }

  // ---------- accounts ----------
  @PostMapping("/sign-in")
  AdminAccounts.Token signIn(@RequestBody SignIn b) {
    return accounts.signIn(b.username(), b.password());
  }

  @PostMapping("/sign-out")
  Answer signOut(@RequestHeader("Authorization") String header) {
    accounts.signOut(header.substring("Bearer ".length()));
    return new Answer("ok");
  }

  @GetMapping("/info")
  Info info(@RequestAttribute AdminUser admin) {
    LocalDate today = companies.today();
    return new Info(rules.company(), rules.companyEn(), "", YearMonth.from(today), today, settings.loginPin(),
        new Me(admin.username(), admin.name(), admin.role(), admin.mustChange(), accounts.waiting(admin)));
  }

  @PostMapping("/password")
  Switch password(@RequestAttribute AdminUser admin, @RequestBody Passwords b) {
    accounts.changePassword(admin, b.oldPassword(), b.newPassword());
    return new Switch(true);
  }

  @GetMapping("/users")
  List<AdminAccounts.Listed> users(@RequestAttribute AdminUser admin) {
    return accounts.list(admin);
  }

  @PostMapping("/users")
  Username createUser(@RequestAttribute AdminUser admin, @RequestBody NewUser b) {
    return new Username(accounts.create(admin, b.username(), b.name(), b.password(), b.role()));
  }

  @PostMapping("/users/{username}/action")
  AdminAccounts.ActionResult userAction(@RequestAttribute AdminUser admin, @PathVariable String username, @RequestBody Action b) {
    return accounts.act(admin, username, b.action());
  }

  @GetMapping("/log")
  Log log(@RequestAttribute AdminUser admin) {
    AdminAccounts.needOwner(admin);
    return new Log(settings.lastChanges(200).stream().map(c -> new Change(Text.stamp(c.at()), c.who(), c.action(), c.detail())).toList(), "");
  }

  // ---------- attendance and requests ----------
  @GetMapping("/day")
  ReportService.Day day(@RequestParam(required = false) LocalDate date) {
    var company = companies.load();
    return reports.day(company, date == null ? company.today : date);
  }

  @PostMapping("/attendance")
  AttendanceService.Corrected correct(@RequestAttribute AdminUser admin, @RequestBody Correction b) {
    return attendance.correct(admin.signature(), Text.text(b.date()), b.staffId(), b.in(), b.out(), b.excuse(), b.note());
  }

  @GetMapping("/requests")
  RequestLists.Waiting requests() {
    return lists.forAdmin(companies.load());
  }

  @PostMapping("/requests/{id}/decide")
  Answer decide(@RequestAttribute AdminUser admin, @PathVariable String id, @RequestBody Decision b) {
    return new Answer(requests.adminDecide(admin, id, b.approve(), b.note()));
  }

  @GetMapping("/days-off")
  RequestLists.DaysOff daysOff() {
    return lists.daysOff(companies.load());
  }

  @PostMapping("/days-off")
  RequestService.DayOffSet setDayOff(@RequestAttribute AdminUser admin, @RequestBody SetDayOff b) {
    return requests.setDayOff(admin, b.staffId(), b.date());
  }

  @DeleteMapping("/days-off/{id}")
  Switch removeDayOff(@RequestAttribute AdminUser admin, @PathVariable String id) {
    requests.removeDayOff(admin, id);
    return new Switch(true);
  }

  @PutMapping("/days-off/max")
  Count offMax(@RequestAttribute AdminUser admin, @RequestBody Count b) {
    if (b.value() == null || b.value() < 0 || b.value() > 200) throw new RuleException("សូមដាក់ចំនួនពី 0 ដល់ 200");
    return lock.run(() -> {
      settings.setOffMax(b.value());
      settings.log(companies.now(), admin.signature(), "ប្តូរចំនួនអ្នកឈប់ក្នុងមួយថ្ងៃ", b.value().toString());
      return b;
    });
  }

  // ---------- reports ----------
  private YearMonth month(String text) {
    YearMonth month = Text.month(text);
    return month == null ? YearMonth.from(companies.today()) : month;
  }

  @GetMapping("/month")
  ReportService.Month monthReport(@RequestParam String month) {
    return reports.month(companies.load(), month(month));
  }

  @GetMapping("/month-table")
  ReportService.Grid monthTable(@RequestParam String month) {
    return reports.grid(companies.load(), month(month));
  }

  // ---------- staff ----------
  @GetMapping("/staff")
  List<StaffAdmin.Row> staff() {
    return staff.list();
  }

  @PostMapping("/staff")
  StaffAdmin.Saved saveStaff(@RequestAttribute AdminUser admin, @RequestBody StaffForm b) {
    return staff.save(admin, b.staff(), b.oldId());
  }

  // ---------- payroll ----------
  /** Works out the month without saving. No inputs = only show what is saved. */
  @PostMapping("/payroll/{month}/calculate")
  PayrollService.Payroll calculate(@PathVariable String month, @RequestBody PayrollForm b) {
    return payroll.calculate(month, b.rate(), b.inputs());
  }

  @PutMapping("/payroll/{month}")
  PayrollService.Payroll savePayroll(@RequestAttribute AdminUser admin, @PathVariable String month, @RequestBody PayrollForm b) {
    return payroll.save(admin, month, b.rate(), b.inputs(), b.publish());
  }

  // ---------- settings ----------
  @PutMapping("/login-pin")
  Switch loginPin(@RequestAttribute AdminUser admin, @RequestBody Switch b) {
    return lock.run(() -> {
      settings.setLoginPin(b.on());
      settings.log(companies.now(), admin.signature(), b.on() ? "បើក PIN បុគ្គលិក" : "បិទ PIN បុគ្គលិក", "");
      return b;
    });
  }

  @GetMapping("/offices")
  List<Office> offices() {
    return settings.offices().stream().map(o -> new Office(o.name(), o.lat(), o.lng(), o.radiusM())).toList();
  }

  @PostMapping("/offices")
  List<Office> saveOffice(@RequestAttribute AdminUser admin, @RequestBody OfficeForm b) {
    String name = Text.clean(b.name());
    if (name.isEmpty()) throw new RuleException("សូមដាក់ឈ្មោះគម្រោង");
    Double lat = b.lat(), lng = b.lng();
    if (lat == null || lng == null || !(Math.abs(lat) <= 90) || !(Math.abs(lng) <= 180) || (lat == 0 && lng == 0)) {
      throw new RuleException("ទីតាំង (Lat, Lng) មិនត្រឹមត្រូវ");
    }
    double typed = Text.money(b.radius()), radius = typed > 0 ? typed : rules.maxDistanceM();
    lock.run(() -> {
      settings.saveOffice(new OfficeRule.Office(name, lat, lng, radius), Text.clean(b.oldName()));
      settings.log(companies.now(), admin.signature(), "រក្សាទុកគម្រោង",
          name + " · " + Text.number(lat) + ", " + Text.number(lng) + " · " + Text.number(radius) + "m");
      return true;
    });
    return offices();
  }

  @DeleteMapping("/offices")
  List<Office> deleteOffice(@RequestAttribute AdminUser admin, @RequestParam String name) {
    lock.run(() -> {
      settings.deleteOffice(Text.clean(name));
      settings.log(companies.now(), admin.signature(), "លុបគម្រោង", name);
      return true;
    });
    return offices();
  }
}
