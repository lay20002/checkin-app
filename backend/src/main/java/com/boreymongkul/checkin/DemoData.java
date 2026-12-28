package com.boreymongkul.checkin;

import static com.boreymongkul.checkin.LeaveRequest.Kind.DAY_OFF;
import static com.boreymongkul.checkin.LeaveRequest.Kind.LATE;
import static com.boreymongkul.checkin.LeaveRequest.Kind.LEAVE;
import static com.boreymongkul.checkin.LeaveRequest.Status.APPROVED;
import static com.boreymongkul.checkin.LeaveRequest.Status.REJECTED;
import static com.boreymongkul.checkin.LeaveRequest.Status.WAIT_HR;
import static com.boreymongkul.checkin.LeaveRequest.Status.WAIT_MANAGER;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Invented staff with two months of attendance, for trying the app. Runs only with the "demo" setting, and only
 * when the staff table is empty. No real person, phone number or salary is in this file.
 */
@Component
@Profile("demo")
@Order(2)
class DemoData implements ApplicationRunner {
  private final StaffRepository staff;
  private final RequestRepository requests;
  private final AttendanceRepository attendance;
  private final SettingsRepository settings;
  private final StatusRule statusRule;
  private final CompanyLoader companies;
  private final PayrollService payroll;
  private final AdminUserRepository admins;
  private final WriteLock lock;

  DemoData(StaffRepository staff, RequestRepository requests, AttendanceRepository attendance, SettingsRepository settings, StatusRule statusRule,
      CompanyLoader companies, PayrollService payroll, AdminUserRepository admins, WriteLock lock) {
    this.staff = staff;
    this.requests = requests;
    this.attendance = attendance;
    this.settings = settings;
    this.statusRule = statusRule;
    this.companies = companies;
    this.payroll = payroll;
    this.admins = admins;
    this.lock = lock;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (!staff.all().isEmpty()) return;
    lock.run(() -> {
      LocalDate today = companies.today();
      settings.saveOffice(new OfficeRule.Office("MK6", 11.5512, 104.9287, 150), "");
      people(today).forEach(s -> staff.save(s, "", null));
      attendance(today);
      requests(today);
      // Last month's payslips are already issued, so the Payslip screen has something to show
      List<PayrollService.Typed> typed = new ArrayList<>();
      for (Staff s : staff.all()) {
        int i = typed.size();
        typed.add(new PayrollService.Typed(s.id(), null, null, i % 3 == 0 ? "35" : "20", i % 2 == 0 ? "15" : "0", null, null, null, i == 1 ? "10" : "0", null));
      }
      payroll.save(admins.find("admin").orElseThrow(), YearMonth.from(today).minusMonths(1).toString(), "4000", typed, true);
      return true;
    });
  }

  private static Staff person(String id, String name, String gender, String dept, String role, String branch, double salary, LocalDate join,
      LocalDate probation, boolean active, Access access) {
    int n = Integer.parseInt(id.substring(1));
    return new Staff(id, name, "", 18.0, role, "012 000 " + id.substring(1), probation, LocalDate.of(1990 + n % 10, 1 + n % 9, 15), join, branch, salary,
        null, "1234", gender.equals("M") ? "ប្រុស / M" : "ស្រី / F", "នៅលីវ / Single", dept, "", "", active, null, null, access, null);
  }

  private static List<Staff> people(LocalDate today) {
    return List.of(
        person("S001", "សុខ ដារ៉ា", "M", "Accounting", "Accountant", "MK5", 450, LocalDate.of(2023, 3, 1), null, true, Access.STAFF),
        person("S002", "ចាន់ សុភា", "F", "Sales", "Sales Executive", "", 380, LocalDate.of(2024, 6, 10), null, true, Access.STAFF),
        person("S003", "គឹម លីណា", "F", "HR", "HR Officer", "MK5", 520, LocalDate.of(2022, 1, 17), null, true, Access.HR),
        person("S004", "ហេង វិសាល", "M", "IT", "IT Support", "MK5", 400, LocalDate.of(2023, 9, 4), null, false, Access.STAFF),
        person("S005", "លឹម សុជាតា", "F", "Sales", "Sales Manager", "MK5", 750, LocalDate.of(2021, 5, 3), null, true, Access.MANAGER),
        person("S006", "ជា សុវណ្ណ", "M", "Engineering", "Site Engineer", "MK6", 600, LocalDate.of(2022, 8, 15), null, true, Access.STAFF),
        person("S007", "ប៊ុន ស្រីពៅ", "F", "Accounting", "Cashier", "MK5", 320, today.minusDays(40), today.plusDays(50), true, Access.STAFF),
        person("S008", "ម៉ៅ សំណាង", "M", "Sales", "Sales Executive", "MK6", 380, LocalDate.of(2024, 2, 12), null, true, Access.STAFF),
        person("S009", "ទេព រតនា", "M", "Accounting", "Accounting Manager", "MK5", 800, LocalDate.of(2020, 11, 2), null, true, Access.MANAGER),
        person("S010", "នួន ចិន្តា", "F", "QS", "Quantity Surveyor", "MK6", 550, LocalDate.of(2025, 1, 6), null, true, Access.STAFF));
  }

  /** Mostly on time, some late, a few forgotten check-outs. Nobody has checked in today yet. */
  private void attendance(LocalDate today) {
    var company = companies.load();
    for (int i = 62; i >= 1; i--) {
      LocalDate d = today.minusDays(i);
      for (int k = 0; k < company.staff.size(); k++) {
        Staff s = company.staff.get(k);
        int n = (i * 7 + k * 13) % 29;
        if (!s.active() || d.isBefore(s.joinDate()) || !company.worksOn(s, d) || n == 5) continue;
        LocalTime in = n == 11 || n == 23 ? LocalTime.of(8, 47).plusMinutes(n % 20) : LocalTime.of(8, 8).plusMinutes(n * 5 % 30);
        LocalTime out = n == 17 ? LocalTime.of(16, 30) : LocalTime.of(17, 1).plusMinutes(n * 3 % 25);
        attendance.add(s, d, Punch.Type.IN, in, statusRule.decide(Punch.Type.IN, in, null, ""), 11.532968, 104.993419, 12L + n, "");
        if (n != 19 && !(k == 0 && i == 3)) attendance.add(s, d, Punch.Type.OUT, out, statusRule.decide(Punch.Type.OUT, out, null, ""), 11.532968, 104.993419, 12L + n, "");
      }
    }
  }

  private void request(LocalDate today, int n, int sent, String staffId, LeaveRequest.Kind kind, LeaveType type, int from, int to, Double days,
      String half, String time, String reason, LeaveRequest.Status status, String decided, String manager) {
    requests.add(new LeaveRequest(0, "R" + n, today.plusDays(sent).atTime(9, 20), staffId, companies.load().byId(staffId).name(), kind, type,
        today.plusDays(from), today.plusDays(to), days, half, time == null ? null : LocalTime.parse(time), reason, status, decided, manager, null));
  }

  private void requests(LocalDate today) {
    var annual = LeaveType.ANNUAL;
    String off = "ថ្ងៃឈប់ប្រចាំសប្តាហ៍";
    request(today, 7, -20, "S006", LEAVE, annual, -18, -18, 1.0, null, null, "កិច្ចការផ្ទាល់ខ្លួន", APPROVED, hr(today, -19), "");
    request(today, 8, -33, "S001", LEAVE, annual, -31, -30, 2.0, null, null, "បុណ្យគ្រួសារ", APPROVED, hr(today, -32), manager(today, -33));
    request(today, 9, -12, "S001", LEAVE, annual, -10, -9, 2.0, null, null, "ទៅលេងស្រុកកំណើត", REJECTED, hr(today, -11), manager(today, -12));
    request(today, 10, -6, "S001", LEAVE, LeaveType.SICK, -5, -5, 1.0, null, null, "ឈឺក្តៅខ្លួន", APPROVED, hr(today, -5), manager(today, -6));
    request(today, 11, -3, "S001", LATE, null, -2, -2, null, null, "09:00", "ស្ទះចរាចរណ៍", APPROVED, hr(today, -2), manager(today, -3));
    request(today, 12, -2, "S010", LEAVE, annual, 0, 0, 1.0, null, null, "កិច្ចការគ្រួសារ", APPROVED, hr(today, -1), "");
    request(today, 13, -1, "S002", DAY_OFF, null, 7, 7, null, null, null, off, APPROVED, today.minusDays(1) + " 15:30 · Manager លឹម សុជាតា (Sales)",
        "✅ Manager លឹម សុជាតា (Sales) " + today.minusDays(1) + " 15:30");
    request(today, 14, -1, "S009", LATE, null, 1, 1, null, null, "10:00", "ប្រជុំខាងក្រៅ", WAIT_HR, "", "");
    request(today, 16, -1, "S006", LEAVE, annual, 15, 17, 3.0, null, null, "រៀបចំផ្ទះ", WAIT_HR, "", "");
    request(today, 17, 0, "S002", LEAVE, LeaveType.SICK, 2, 2, 0.5, "AM", null, "ឈឺក្បាល", WAIT_MANAGER, "", "");
    request(today, 18, 0, "S007", LATE, null, 1, 1, null, null, "09:15", "ទៅពេទ្យ", WAIT_MANAGER, "", "");
    request(today, 19, 0, "S008", DAY_OFF, null, 9, 9, null, null, null, off, WAIT_MANAGER, "", "");
    request(today, 20, 0, "S001", LEAVE, annual, 9, 10, 2.0, null, null, "ទៅលេងស្រុកកំណើត", WAIT_MANAGER, "", "");
  }

  private static String hr(LocalDate today, int day) {
    return today.plusDays(day) + " 14:05 · HR គឹម លីណា";
  }

  private static String manager(LocalDate today, int day) {
    return "✅ Manager ទេព រតនា (Accounting) " + today.plusDays(day) + " 10:00";
  }
}
