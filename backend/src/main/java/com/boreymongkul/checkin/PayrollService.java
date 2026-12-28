package com.boreymongkul.checkin;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Monthly payroll and payslips. In Code.gs: adminPayroll(), adminSavePayroll() and getMyPayslips(). */
@Service
class PayrollService {
  static final String ISSUED = "បានចេញ", DRAFT = "ព្រាង";

  /** What Admin typed for one person. A field that is missing keeps the saved number. */
  record Typed(String id, String absent, String lateMin, String allowance, String bonus, String th13, String nssf, String tax, String other, String note) {}

  record Line(String id, String name, String role, double salary, int workDays, double absent, double lateMin, double absentDed, double lateDed,
      double allowance, double bonus, double th13, double gross, double nssf, double nssfKhr, int dependents, double taxBase, double taxKhr,
      double tax, double other, double net, double netKhr, double rate, String status, String note, LocalDate joinDate, boolean inactive) {}

  record Total(double gross, double nssf, double tax, double net) {}

  record Payroll(YearMonth month, double rate, int workDays, List<Line> list, Total total, boolean nssfAuto, boolean taxAuto, boolean published) {}

  private final CompanyRules rules;
  private final CompanyLoader companies;
  private final ReportService reports;
  private final PayCalculator calculator;
  private final PayrollRepository payroll;
  private final SettingsRepository settings;
  private final WriteLock lock;

  PayrollService(CompanyRules rules, CompanyLoader companies, ReportService reports, PayCalculator calculator, PayrollRepository payroll,
      SettingsRepository settings, WriteLock lock) {
    this.rules = rules;
    this.companies = companies;
    this.reports = reports;
    this.calculator = calculator;
    this.payroll = payroll;
    this.settings = settings;
    this.lock = lock;
  }

  /** @param typed null = only show. Then payslips that were issued stay exactly as they were. */
  Payroll calculate(String monthText, String rateText, List<Typed> typed) {
    YearMonth month = month(monthText);
    return calculate(companies.load(), month, payroll.month(month.toString()), rateText, typed);
  }

  private static YearMonth month(String text) {
    YearMonth month = Text.month(text);
    if (month == null) throw new RuleException("ខែមិនត្រឹមត្រូវ");
    return month;
  }

  private Payroll calculate(Company company, YearMonth month, List<PayrollRepository.Saved> savedRows, String rateText, List<Typed> typed) {
    Map<String, PayrollRepository.Saved> saved = savedRows.stream().collect(Collectors.toMap(PayrollRepository.Saved::staffId, Function.identity()));
    Map<String, ReportService.MonthLine> times = reports.monthLines(company, month).stream()
        .collect(Collectors.toMap(ReportService.MonthLine::id, Function.identity()));
    Map<String, Typed> typedBy = new HashMap<>();
    if (typed != null) typed.forEach(t -> typedBy.put(t.id(), t));
    double rate = Text.money(rateText);
    if (rate < 0) throw new RuleException("អត្រាប្តូរប្រាក់មិនត្រឹមត្រូវ");
    if (rate == 0) rate = savedRows.isEmpty() ? rules.pay().khrPerUsd() : savedRows.getFirst().rate();

    List<Line> list = new ArrayList<>();
    for (Staff s : company.staff) {
      var old = saved.get(s.id());
      list.add(typed == null && old != null && old.issued() ? line(old, s)
          : line(company, month, s, old, times.get(s.id()), typedBy.get(s.id()), rate));
    }
    Total total = new Total(sum(list, Line::gross), sum(list, Line::nssf), sum(list, Line::tax), sum(list, Line::net));
    long workDays = Company.days(month.atDay(1), month.atEndOfMonth()).stream().filter(company::workDay).count();
    return new Payroll(month, rate, (int) workDays, list, total, rules.pay().nssf(), rules.pay().salaryTax(),
        list.stream().anyMatch(x -> x.status().equals(ISSUED)));
  }

  private static double sum(List<Line> list, java.util.function.ToDoubleFunction<Line> part) {
    double total = 0; // a plain loop: the same order of adding as the old app
    for (Line x : list) total += part.applyAsDouble(x);
    return PayCalculator.cents(total);
  }

  private Line line(Company company, YearMonth month, Staff s, PayrollRepository.Saved old, ReportService.MonthLine time, Typed typed, double rate) {
    Typed t = typed == null ? new Typed(s.id(), null, null, null, null, null, null, null, null, null) : typed;
    // Typed first, then saved, then counted from attendance. Unpaid leave counts as absent.
    double absent = !Text.text(t.absent()).isEmpty() ? Math.max(0, Text.money(t.absent()))
        : old != null ? old.absent() : time == null ? 0 : time.absent() + time.unpaid();
    double lateMin = !Text.text(t.lateMin()).isEmpty() ? Math.max(0, Text.money(t.lateMin()))
        : old != null ? old.lateMin() : time == null ? 0 : time.lateMin();
    // A saved NSSF or tax that was worked out automatically is not a typed number
    double oldNssf = old == null || old.nssfKhr() != 0 ? 0 : old.nssf(), oldTax = old == null || old.taxKhr() != 0 ? 0 : old.tax();
    double salary = s.salary() == null ? 0 : s.salary();
    int dependents = s.dependents() == null ? 0 : s.dependents();
    int workDays = Math.max(1, company.workDays(s, month.atDay(1), month.atEndOfMonth()));
    var r = calculator.calculate(new PayCalculator.Input(salary, workDays, absent, lateMin,
        pick(t.allowance(), old == null ? 0 : old.allowance()), pick(t.bonus(), old == null ? 0 : old.bonus()), pick(t.th13(), old == null ? 0 : old.th13()),
        pick(t.nssf(), oldNssf), pick(t.tax(), oldTax), pick(t.other(), old == null ? 0 : old.other()), dependents, rate));
    return new Line(s.id(), s.name(), s.role(), salary, workDays, absent, lateMin, r.absentDed(), r.lateDed(), r.allowance(), r.bonus(), r.th13(),
        r.gross(), r.nssf(), r.nssfKhr(), dependents, r.taxBase(), r.taxKhr(), r.tax(), r.other(), r.net(), r.netKhr(), rate,
        old == null ? "" : old.issued() ? ISSUED : DRAFT, t.note() != null ? t.note() : old == null ? "" : old.note(), s.joinDate(), !s.active());
  }

  private static double pick(String typed, double saved) {
    return typed == null ? saved : Text.money(typed);
  }

  private static Line line(PayrollRepository.Saved x, Staff s) {
    return new Line(x.staffId(), x.staffName(), x.role(), x.salary(), x.workDays(), x.absent(), x.lateMin(), x.absentDed(), x.lateDed(), x.allowance(),
        x.bonus(), x.th13(), x.gross(), x.nssf(), x.nssfKhr(), x.dependents(), x.taxBase(), x.taxKhr(), x.tax(), x.other(), x.net(), x.netKhr(), x.rate(),
        x.issued() ? ISSUED : DRAFT, x.note(), s.joinDate(), !s.active());
  }

  /** Saves a draft, or issues the payslips so staff can see them. */
  Payroll save(AdminUser admin, String monthText, String rateText, List<Typed> typed, boolean issue) {
    YearMonth month = month(monthText);
    return lock.run(() -> {
      var before = payroll.month(month.toString());
      Payroll p = calculate(companies.load(), month, before, rateText, typed == null ? List.of() : typed);
      var now = companies.now();
      String status = issue ? ISSUED : DRAFT;
      var list = p.list().stream().map(x -> new Line(x.id(), x.name(), x.role(), x.salary(), x.workDays(), x.absent(), x.lateMin(), x.absentDed(),
          x.lateDed(), x.allowance(), x.bonus(), x.th13(), x.gross(), x.nssf(), x.nssfKhr(), x.dependents(), x.taxBase(), x.taxKhr(), x.tax(), x.other(),
          x.net(), x.netKhr(), x.rate(), status, x.note(), x.joinDate(), x.inactive())).toList();
      var rows = list.stream().map(x -> new PayrollRepository.Saved(month.toString(), x.id(), x.name(), x.role(), x.salary(), x.workDays(), x.absent(),
          x.lateMin(), x.absentDed(), x.lateDed(), x.allowance(), x.bonus(), x.th13(), x.gross(), x.nssf(), x.nssfKhr(), x.dependents(), x.taxBase(),
          x.taxKhr(), x.tax(), x.other(), x.net(), x.netKhr(), x.rate(), issue, x.note(), now)).toList();
      payroll.replace(month.toString(), rows);
      String changes = changes(before, rows);
      settings.log(now, admin.signature(), issue ? "ចេញ Payslip" : "រក្សាទុក Payroll (ព្រាង)",
          "ខែ " + month + (changes.isEmpty() ? "" : " · " + changes));
      return new Payroll(month, p.rate(), p.workDays(), list, p.total(), p.nssfAuto(), p.taxAuto(), issue);
    });
  }

  private record Column(String name, java.util.function.ToDoubleFunction<PayrollRepository.Saved> value) {}

  private static final List<Column> LOGGED = List.of(
      new Column("ឧបត្ថម្ភ", PayrollRepository.Saved::allowance), new Column("រង្វាន់/OT", PayrollRepository.Saved::bonus),
      new Column("ប្រាក់ខែទី១៣", PayrollRepository.Saved::th13), new Column("ប.ស.ស", PayrollRepository.Saved::nssf),
      new Column("ពន្ធ", PayrollRepository.Saved::tax), new Column("កាត់ផ្សេងៗ", PayrollRepository.Saved::other),
      new Column("ទទួល", PayrollRepository.Saved::net));

  /** "Name: bonus 0→50, net 300→350 | ..." for the log of changes. */
  private static String changes(List<PayrollRepository.Saved> before, List<PayrollRepository.Saved> after) {
    Map<String, PayrollRepository.Saved> old = before.stream().collect(Collectors.toMap(PayrollRepository.Saved::staffId, Function.identity()));
    List<String> people = new ArrayList<>();
    for (var x : after) {
      var was = old.get(x.staffId());
      List<String> parts = new ArrayList<>();
      for (Column c : LOGGED) {
        double a = was == null ? 0 : c.value().applyAsDouble(was), b = c.value().applyAsDouble(x);
        if (a != b) parts.add(c.name() + " " + Text.number(a) + "→" + Text.number(b));
      }
      if (!parts.isEmpty()) people.add(x.staffName() + ": " + String.join(", ", parts));
    }
    return String.join(" | ", people);
  }

  record Payslip(String month, String id, String name, String role, double salary, int workDays, double absent, double lateMin, double absentDed,
      double lateDed, double allowance, double bonus, double th13, double gross, double nssf, double nssfKhr, int dependents, double taxBase,
      double taxKhr, double tax, double other, double net, double netKhr, double rate, String status, String note) {}

  List<Payslip> payslips(Staff s) {
    return payroll.issuedTo(s.id()).stream().map(x -> new Payslip(x.month(), x.staffId(), x.staffName(), x.role(), x.salary(), x.workDays(), x.absent(),
        x.lateMin(), x.absentDed(), x.lateDed(), x.allowance(), x.bonus(), x.th13(), x.gross(), x.nssf(), x.nssfKhr(), x.dependents(), x.taxBase(),
        x.taxKhr(), x.tax(), x.other(), x.net(), x.netKhr(), x.rate(), ISSUED, x.note())).toList();
  }
}
