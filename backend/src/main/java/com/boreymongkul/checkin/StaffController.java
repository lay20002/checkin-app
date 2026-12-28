package com.boreymongkul.checkin;

import static com.boreymongkul.checkin.LeaveRequest.Kind.DAY_OFF;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What the Staff page calls. Every call carries the token from sign-in. Payslips ask for the PIN again. */
@RestController
@RequestMapping("/api/staff")
class StaffController {
  record SignIn(String staffId, String pin) {}

  record Token(String token) {}

  record Who(String token) {}

  record Tap(String token, Double lat, Double lng) {}

  record NewRequest(String token, String kind, RequestService.Form form) {}

  record Decision(String token, String requestId, boolean approve, String note) {}

  record MonthOf(String token, String month) {}

  record Cancel(String token, String requestId) {}

  record Answer(String message) {}

  record Profile(String id, String name, String role, String phone, LocalDate probationEnd, boolean onProbation, String photo, LocalDate birthday,
      LocalDate joinDate, String branch, String dept, String gender) {}

  record DayTimes(LocalDate date, String in, String inStatus, String out, String outStatus) {}

  record MyRequest(String id, String decided, boolean canCancel, boolean cancelled, String kind, String type, LocalDate from, LocalDate to,
      String days, String time, String reason, String status, int photo) {}

  record Holiday(LocalDate date, String name) {}

  record MyData(Profile staff, Company.Balance balance, List<Company.TypeBalance> leaveTypes, List<MyRequest> requests, List<DayTimes> history,
      DayTimes today, boolean flexOff, List<RequestLists.TeamDayOff> offList, String workStart, String workEnd, String halfAm, String halfPm,
      String holidayToday, List<Holiday> holidays, List<String> managerOf, boolean isHr, List<RequestService.Missed> missOut) {}

  private final CompanyLoader companies;
  private final CompanyRules rules;
  private final StaffSignIn signIn;
  private final StaffRepository staff;
  private final AttendanceRepository attendance;
  private final AttendanceService attendanceService;
  private final RequestService requests;
  private final RequestLists lists;
  private final ReportService reports;
  private final PayrollService payroll;

  StaffController(CompanyLoader companies, CompanyRules rules, StaffSignIn signIn, StaffRepository staff, AttendanceRepository attendance,
      AttendanceService attendanceService, RequestService requests, RequestLists lists, ReportService reports, PayrollService payroll) {
    this.companies = companies;
    this.rules = rules;
    this.signIn = signIn;
    this.staff = staff;
    this.attendance = attendance;
    this.attendanceService = attendanceService;
    this.requests = requests;
    this.lists = lists;
    this.reports = reports;
    this.payroll = payroll;
  }

  @PostMapping("/sign-in")
  Token signIn(@RequestBody SignIn b) {
    return new Token(signIn.signIn(companies.load(), b.staffId(), b.pin()));
  }

  @PostMapping("/sign-out")
  Answer signOut(@RequestBody Who who) {
    signIn.signOut(who.token());
    return new Answer("ok");
  }

  /** Everything the Home screen shows. In Code.gs: getMyData(). */
  @PostMapping("/my-data")
  MyData myData(@RequestBody Who who) {
    var company = companies.load();
    Staff me = signIn.session(company, who.token());
    LocalDate today = company.today;
    var history = history(me);
    var balances = company.balances(me, today.getYear());
    return new MyData(
        new Profile(me.id(), me.name(), me.role(), me.phone(), me.probationEnd(), me.onProbation(today), staff.photo(me.id()), me.birthday(),
            me.joinDate(), me.branch(), me.dept(), me.gender()),
        company.balance(me, today.getYear()), balances,
        company.requests.reversed().stream().filter(r -> r.staffId().equals(me.id())).limit(10).map(r -> mine(r, today)).toList(),
        history,
        history.stream().filter(d -> d.date().equals(today)).findFirst().orElse(new DayTimes(today, "", "", "", "")),
        me.flex(), lists.teamDaysOff(company, me),
        Text.hm(rules.workStart()), Text.hm(rules.workEnd()), Text.hm(rules.halfAmStart()), Text.hm(rules.halfPmEnd()),
        company.holidays.getOrDefault(today, ""),
        company.holidays.entrySet().stream().filter(h -> !h.getKey().isBefore(today)).limit(5).map(h -> new Holiday(h.getKey(), h.getValue())).toList(),
        me.manages().isEmpty() ? List.of() : List.of(me.manages()), me.access() == Access.HR,
        requests.missed(company, me));
  }

  private static MyRequest mine(LeaveRequest r, LocalDate today) {
    return new MyRequest(r.id(), r.decided().length() < 10 ? "" : r.decided().substring(0, 10), RequestService.canCancel(r, today),
        r.kind() == DAY_OFF && r.decided().contains("បោះបង់"), r.kind().label, r.typeLabel(), r.fromDate(), r.toDate(), Text.number(r.days()),
        r.timeText(), r.reason(), r.status().label, r.photo() == null ? 0 : 1);
  }

  /** The last 14 days with a check-in or check-out, newest first. */
  private List<DayTimes> history(Staff me) {
    return attendance.lastDays(me.id(), 14).stream().collect(Collectors.groupingBy(Punch::workDate, java.util.LinkedHashMap::new, Collectors.toList()))
        .values().stream().map(StaffController::times).toList();
  }

  private static DayTimes times(Collection<Punch> day) {
    var date = day.iterator().next().workDate();
    var in = day.stream().filter(p -> !p.deleted() && p.type() == Punch.Type.IN).findFirst();
    var out = day.stream().filter(p -> !p.deleted() && p.type() == Punch.Type.OUT).findFirst();
    return new DayTimes(date, in.map(Punch::hm).orElse(""), in.map(Punch::status).orElse(""), out.map(Punch::hm).orElse(""), out.map(Punch::status).orElse(""));
  }

  @PostMapping("/check-in")
  AttendanceService.Result checkIn(@RequestBody Tap tap) {
    return attendanceService.record(Punch.Type.IN, tap.token(), tap.lat(), tap.lng());
  }

  @PostMapping("/check-out")
  AttendanceService.Result checkOut(@RequestBody Tap tap) {
    return attendanceService.record(Punch.Type.OUT, tap.token(), tap.lat(), tap.lng());
  }

  private Staff who(String token) {
    return signIn.session(companies.load(), token);
  }

  @PostMapping("/requests")
  RequestService.Sent send(@RequestBody NewRequest r) {
    var form = r.form() == null ? new RequestService.Form(null, null, null, null, null, null, null, null) : r.form();
    return requests.submit(who(r.token()).id(), r.kind(), form);
  }

  @PostMapping("/days-off/cancel")
  LocalDate cancel(@RequestBody Cancel c) {
    return requests.cancelDayOff(who(c.token()).id(), c.requestId());
  }

  @PostMapping("/report")
  ReportService.MyMonth report(@RequestBody MonthOf m) {
    var company = companies.load();
    Staff me = signIn.session(company, m.token());
    YearMonth month = Text.month(m.month());
    return reports.mine(company, me, month == null ? YearMonth.from(company.today) : month);
  }

  @PostMapping("/payslips")
  List<PayrollService.Payslip> payslips(@RequestBody SignIn who) {
    return payroll.payslips(signIn.checkForPayslip(companies.load(), who.staffId(), who.pin()));
  }

  // ---------- Manager ----------
  @PostMapping("/team")
  RequestLists.Waiting team(@RequestBody Who who) {
    var company = companies.load();
    return lists.forManager(company, signIn.session(company, who.token()));
  }

  @PostMapping("/team/decide")
  Answer teamDecide(@RequestBody Decision d) {
    return new Answer(requests.managerDecide(who(d.token()).id(), d.requestId(), d.approve(), d.note()));
  }

  // ---------- HR ----------
  @PostMapping("/hr")
  RequestLists.HrList hr(@RequestBody Who who) {
    var company = companies.load();
    Staff me = signIn.session(company, who.token());
    RequestService.needHr(me);
    return lists.forHr(company, me);
  }

  @PostMapping("/hr/decide")
  Answer hrDecide(@RequestBody Decision d) {
    return new Answer(requests.hrDecide(who(d.token()).id(), d.requestId(), d.approve(), d.note()));
  }
}
