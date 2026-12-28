package com.boreymongkul.checkin;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** The day list, the monthly report and the monthly table. In Code.gs: adminDay_(), computeMonth_() and attendanceGrid_(). */
@Service
class ReportService {
  private final AttendanceRepository attendance;
  private final StatusRule statusRule;

  ReportService(AttendanceRepository attendance, StatusRule statusRule) {
    this.attendance = attendance;
    this.statusRule = statusRule;
  }

  // ==================== one day ====================

  record DayPerson(String id, String name, String role, String phone, String photo, String state, String inTime, String inStatus,
      String outTime, String outStatus, String map, String dist, String leave, String lateNote, String edited) {}

  record Day(LocalDate date, boolean workDay, String holiday, List<DayPerson> list) {}

  Day day(Company company, LocalDate date) {
    Map<String, Punch> ins = new HashMap<>(), outs = new HashMap<>();
    Map<String, String> edited = new HashMap<>();
    for (Punch p : attendance.between(date, date)) {
      if (!p.deleted()) (p.type() == Punch.Type.IN ? ins : outs).put(p.staffId(), p);
      if (!p.editNote().isEmpty()) edited.put(p.staffId(), p.editNote());
    }
    var leave = company.onLeave(date);
    Map<String, String> lateNotes = new HashMap<>();
    company.requests.stream().filter(r -> r.kind() == LeaveRequest.Kind.LATE && r.fromDate().equals(date))
        .forEach(r -> lateNotes.put(r.staffId(), r.timeText() + " - " + r.reason() + " (" + r.status().label + ")"));

    var list = company.active().stream().map(s -> {
      Punch in = ins.get(s.id()), out = outs.get(s.id());
      LeaveRequest away = leave.get(s.id());
      String half = away == null ? "" : away.half();
      boolean off = !company.worksOn(s, date);
      String state = in != null ? (statusRule.late(in, half) > 0 ? "late" : "present") : away != null ? "leave" : off ? "off" : "absent";
      String leaveText = away != null ? away.typeLabel() + (half.equals("AM") ? " (ព្រឹក)" : half.equals("PM") ? " (ល្ងាច)" : "")
          : off && in == null ? "🌙 ថ្ងៃឈប់ប្រចាំសប្តាហ៍" : "";
      return new DayPerson(s.id(), s.name(), s.role(), s.phone(), "", state,
          in == null ? "" : in.hm(), in == null ? "" : in.status(), out == null ? "" : out.hm(), out == null ? "" : out.status(),
          in == null ? "" : in.mapUrl(), in == null ? "" : Text.text(in.distanceM()), leaveText,
          lateNotes.getOrDefault(s.id(), ""), edited.getOrDefault(s.id(), ""));
    }).toList();
    return new Day(date, company.workDay(date), company.holidays.getOrDefault(date, ""), list);
  }

  // ==================== month report ====================

  /** One person's month. The order of these is the order of the columns on the page. */
  record MonthLine(String id, String name, String role, int workDays, int present, double absent, int late, int lateMin, int early,
      int forgotOut, double leave, double sick, double annualLeft, double unpaid) {
    List<Object> cells() {
      return List.of(id, name, role, workDays, present, absent, late, lateMin, early, forgotOut, leave, sick, annualLeft, unpaid);
    }
  }

  private static final List<String> HEADER = List.of("Staff ID", "ឈ្មោះ", "តួនាទី", "ថ្ងៃធ្វើការ", "មកធ្វើការ", "អវត្តមាន (គ្មានច្បាប់)", "មកយឺត (ដង)",
      "យឺតសរុប (នាទី)", "ចេញមុន (ដង)", "ភ្លេច Check-out", "ច្បាប់ (ថ្ងៃ)", "ច្បាប់ឈឺ (ថ្ងៃ)", "ច្បាប់ប្រចាំឆ្នាំនៅសល់", "ច្បាប់គ្មានប្រាក់ឈ្នួល (ថ្ងៃ)");

  record Month(YearMonth month, List<String> header, List<List<Object>> rows, long workDays) {}

  Month month(Company company, YearMonth month) {
    var days = daysUntilToday(company, month);
    return new Month(month, HEADER, monthLines(company, month).stream().map(MonthLine::cells).toList(), days.stream().filter(company::workDay).count());
  }

  private static List<LocalDate> daysUntilToday(Company company, YearMonth month) {
    return Company.days(month.atDay(1), month.atEndOfMonth()).stream().filter(d -> !d.isAfter(company.today)).toList();
  }

  List<MonthLine> monthLines(Company company, YearMonth month) {
    var days = daysUntilToday(company, month);
    Map<String, List<Punch>> punches = attendance.between(month.atDay(1), month.atEndOfMonth()).stream()
        .filter(p -> !p.deleted()).collect(Collectors.groupingBy(Punch::staffId));
    Map<String, List<LeaveRequest>> leave = company.requests.stream().filter(LeaveRequest::approvedLeave)
        .collect(Collectors.groupingBy(LeaveRequest::staffId));
    return company.active().stream().map(s -> {
      var myDays = days.stream().filter(d -> company.worksOn(s, d)).toList();

      Map<LocalDate, String> half = new HashMap<>();
      Set<LocalDate> full = new HashSet<>();
      double away = 0, sick = 0, unpaid = 0;
      for (LeaveRequest r : leave.getOrDefault(s.id(), List.of())) {
        String h = r.half();
        for (LocalDate d : myDays) {
          if (!r.covers(d)) continue;
          double n = h.isEmpty() ? 1 : 0.5;
          if (h.isEmpty()) full.add(d); else half.put(d, h);
          if (r.leaveType() == LeaveType.SICK) sick += n; else away += n;
          if (r.leaveType() == LeaveType.UNPAID) unpaid += n;
        }
      }

      Set<LocalDate> in = new HashSet<>(), out = new HashSet<>();
      int late = 0, lateMin = 0, early = 0;
      for (Punch p : punches.getOrDefault(s.id(), List.of())) {
        String h = half.getOrDefault(p.workDate(), "");
        if (p.type() == Punch.Type.IN) {
          in.add(p.workDate());
          int min = statusRule.late(p, h);
          if (min > 0) late++;
          lateMin += min;
        } else {
          out.add(p.workDate());
          if (statusRule.early(p, h) > 0) early++;
        }
      }
      int forgot = (int) in.stream().filter(d -> !out.contains(d) && d.isBefore(company.today)).count();
      // Absent: a working day with no check-in and no full-day leave. Half-day leave and no check-in = half a day absent.
      double absent = myDays.stream().filter(d -> !in.contains(d) && !full.contains(d)).mapToDouble(d -> half.containsKey(d) ? 0.5 : 1).sum();
      return new MonthLine(s.id(), s.name(), s.role(), myDays.size(), in.size(), absent, late, lateMin, early, forgot, away, sick,
          company.balance(s, month.getYear()).left(), unpaid);
    }).toList();
  }

  // ==================== month table: P A H LT NS AL SL ML WL SP UL ====================

  record GridDay(LocalDate date, int dow, boolean work, String holiday) {}

  /** One person on one day. late and early already follow half-day leave. */
  record Scan(LocalDate date, String id, String name, String in, String inStatus, int late, String out, int early, String edit, String half) {}

  record GridPerson(String id, String name, String dept, String role, List<String> codes, Map<String, Integer> count, int lateMin,
      long workDays, List<Boolean> offDays) {}

  record Grid(YearMonth month, String company, String companyEn, String workStart, String workEnd, int grace, List<GridDay> days,
      long workDays, List<GridPerson> staff, List<Scan> scan) {}

  private static final List<String> CODES = List.of("P", "A", "H", "LT", "NS", "AL", "SL", "ML", "WL", "SP", "UL", "AL+");

  Grid grid(Company company, YearMonth month) {
    return grid(company, month, company.active(), attendance.between(month.atDay(1), month.atEndOfMonth()));
  }

  private Grid grid(Company company, YearMonth month, List<Staff> people, List<Punch> punches) {
    var dates = Company.days(month.atDay(1), month.atEndOfMonth());
    // Requests are oldest first, so a later one replaces an earlier one for the same day
    Map<String, LeaveRequest> leave = new HashMap<>();
    company.requests.stream().filter(LeaveRequest::approvedLeave).forEach(r -> dates.stream().filter(r::covers).forEach(d -> leave.put(key(r.staffId(), d), r)));
    Function<String, String> half = k -> leave.containsKey(k) ? leave.get(k).half() : "";

    Map<String, Scan> scans = new TreeMap<>();
    Map<String, List<Punch>> byDay = punches.stream().filter(p -> !p.deleted())
        .collect(Collectors.groupingBy(p -> key(p.staffId(), p.workDate()), LinkedHashMap::new, Collectors.toList()));
    byDay.forEach((k, list) -> {
      Punch in = null, out = null;
      String edit = "";
      for (Punch p : list) {
        if (p.type() == Punch.Type.IN) in = p; else out = p;
        if (!p.editNote().isEmpty()) edit = p.editNote();
      }
      String h = half.apply(k);
      Punch first = list.getFirst();
      scans.put(k, new Scan(first.workDate(), first.staffId(), first.staffName(), in == null ? "" : in.hm(), in == null ? "" : in.status(),
          in == null ? 0 : statusRule.late(in, h), out == null ? "" : out.hm(), out == null ? 0 : statusRule.early(out, h), edit,
          in != null && (h.equals("AM") || h.equals("PM")) ? h : ""));
    });

    var staff = people.stream().map(s -> {
      Map<String, Integer> count = new LinkedHashMap<>();
      CODES.forEach(c -> count.put(c, 0));
      List<String> codes = new ArrayList<>();
      List<Boolean> off = new ArrayList<>();
      int lateMin = 0;
      for (LocalDate d : dates) {
        Scan e = scans.get(key(s.id(), d));
        boolean work = company.worksOn(s, d);
        String code = code(e, leave.get(key(s.id(), d)), work, d, company.today);
        if (!code.isEmpty()) count.merge(code, 1, Integer::sum);
        if (e != null) lateMin += e.late();
        codes.add(code);
        off.add(!work);
      }
      return new GridPerson(s.id(), s.name(), s.dept(), s.role(), codes, count, lateMin, off.stream().filter(o -> !o).count(), off);
    }).toList();

    var days = dates.stream().map(d -> new GridDay(d, d.getDayOfWeek().getValue() % 7, company.workDay(d), company.holidays.getOrDefault(d, ""))).toList();
    return new Grid(month, company.rules.company(), company.rules.companyEn(), Text.hm(company.rules.workStart()), Text.hm(company.rules.workEnd()),
        company.rules.lateAfterMinutes(), days, days.stream().filter(GridDay::work).count(), staff, List.copyOf(scans.values()));
  }

  private static String key(String staffId, LocalDate day) {
    return staffId + "|" + day;
  }

  private static String code(Scan e, LeaveRequest leave, boolean work, LocalDate day, LocalDate today) {
    boolean in = e != null && !e.in().isEmpty(), out = e != null && !e.out().isEmpty();
    String present = e != null && e.late() > 0 ? "LT" : "P";
    if (!work || day.isAfter(today)) return in ? present : "";
    if (leave != null) return leave.half().isEmpty() ? leave.leaveType().code : "H";
    if (in && out) return present;
    if (in || out) return day.equals(today) ? present : "NS";
    return day.equals(today) ? "" : "A";
  }

  // ==================== one person's own month ====================

  record MyDay(LocalDate date, int dow, boolean work, boolean dayOff, String holiday, String code, String in, String out, int late, int early, String inStatus) {}

  record MyMonth(YearMonth month, long workDays, String workStart, String workEnd, Map<String, Integer> count, int lateMin, List<MyDay> days) {}

  MyMonth mine(Company company, Staff s, YearMonth month) {
    Grid g = grid(company, month, List.of(s), attendance.between(s.id(), month.atDay(1), month.atEndOfMonth()));
    GridPerson me = g.staff().getFirst();
    Map<LocalDate, Scan> scans = g.scan().stream().collect(Collectors.toMap(Scan::date, Function.identity()));
    List<MyDay> days = new ArrayList<>();
    for (int i = 0; i < g.days().size(); i++) {
      GridDay d = g.days().get(i);
      Scan e = scans.getOrDefault(d.date(), new Scan(d.date(), s.id(), s.name(), "", "", 0, "", 0, "", ""));
      boolean off = me.offDays().get(i);
      days.add(new MyDay(d.date(), d.dow(), !off, off && d.holiday().isEmpty(), d.holiday(), me.codes().get(i), e.in(), e.out(), e.late(), e.early(), e.inStatus()));
    }
    return new MyMonth(month, me.workDays(), g.workStart(), g.workEnd(), me.count(), me.lateMin(), days);
  }
}
