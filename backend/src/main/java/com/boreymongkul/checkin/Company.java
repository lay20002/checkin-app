package com.boreymongkul.checkin;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Staff, requests and holidays, read once for one page call, with the rules that need all three:
 * who works on which day, and how much leave is left. It only reads. After a change, load a new one.
 */
final class Company {
  record Balance(double quota, double used, double pending, double left) {}

  record TypeBalance(String type, Double quota, double used, double pending, Double left) {}

  final CompanyRules rules;
  final LocalDate today;
  final List<Staff> staff; // everyone, also people who left
  final List<LeaveRequest> requests; // oldest first
  final Map<LocalDate, String> holidays;

  private final Map<String, Staff> byId = new HashMap<>();
  private final Map<String, Set<LocalDate>> approvedOff = new HashMap<>();
  private final boolean someoneFlex;

  Company(CompanyRules rules, LocalDate today, List<Staff> staff, List<LeaveRequest> requests, Map<LocalDate, String> holidays) {
    this.rules = rules;
    this.today = today;
    this.staff = staff;
    this.requests = requests;
    this.holidays = holidays;
    staff.forEach(s -> byId.put(s.id(), s));
    for (LeaveRequest r : requests) {
      if (r.kind() == LeaveRequest.Kind.DAY_OFF && r.status() == LeaveRequest.Status.APPROVED) {
        approvedOff.computeIfAbsent(r.staffId(), k -> new HashSet<>()).add(r.fromDate());
      }
    }
    someoneFlex = staff.stream().anyMatch(s -> s.active() && s.flex());
  }

  // ---------- people ----------
  List<Staff> active() {
    return staff.stream().filter(Staff::active).toList();
  }

  Staff byId(String id) {
    return byId.get(id);
  }

  /** Finds by Staff ID or by name. Spaces and capital letters do not matter. Null when nobody fits. */
  Staff find(String idOrName) {
    String key = Text.norm(idOrName);
    if (key.isEmpty()) return null;
    return staff.stream().filter(s -> Text.norm(s.id()).equals(key) || Text.norm(s.name()).equals(key)).findFirst().orElse(null);
  }

  Staff managerOf(String dept) {
    String key = Text.norm(dept);
    if (key.isEmpty()) return null;
    return staff.stream().filter(s -> s.active() && Text.norm(s.manages()).equals(key)).findFirst().orElse(null);
  }

  String deptOf(LeaveRequest r) {
    return byId.get(r.staffId()).dept();
  }

  // ---------- working days ----------
  static LocalDate weekStart(LocalDate day) {
    return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
  }

  /** At least one person works that day. */
  boolean workDay(LocalDate day) {
    return !holidays.containsKey(day) && (day.getDayOfWeek() != DayOfWeek.SUNDAY || someoneFlex);
  }

  /** Monday to Saturday. Sales, Engineering and QS: every day except their approved day off. */
  boolean worksOn(Staff s, LocalDate day) {
    if (holidays.containsKey(day)) return false;
    if (s.flex()) return !approvedOff.getOrDefault(s.id(), Set.of()).contains(day);
    return day.getDayOfWeek() != DayOfWeek.SUNDAY;
  }

  /** Working days from one date to another, both included. Flexible staff: at most 6 in one week. */
  int workDays(Staff s, LocalDate from, LocalDate to) {
    Map<LocalDate, Integer> weeks = new HashMap<>();
    int total = 0;
    for (LocalDate d : days(from, to)) {
      if (worksOn(s, d)) {
        total++;
        weeks.merge(weekStart(d), 1, Integer::sum);
      }
    }
    return s.flex() ? weeks.values().stream().mapToInt(n -> Math.min(6, n)).sum() : total;
  }

  static List<LocalDate> days(LocalDate from, LocalDate to) {
    return from.datesUntil(to.plusDays(1)).limit(400).toList();
  }

  // ---------- leave ----------
  private double sum(String staffId, int year, boolean waiting, java.util.function.Predicate<LeaveType> type) {
    return requests.stream()
        .filter(r -> r.kind() == LeaveRequest.Kind.LEAVE && r.staffId().equals(staffId) && r.fromDate().getYear() == year && type.test(r.leaveType()))
        .filter(r -> waiting ? r.status().waiting() : r.status() == LeaveRequest.Status.APPROVED)
        .mapToDouble(LeaveRequest::daysOrZero).sum();
  }

  /** Annual leave: allowed, used, waiting and left. */
  Balance balance(Staff s, int year) {
    double quota = s.annualLeaveDays() == null ? rules.annualLeaveDays() : s.annualLeaveDays();
    double used = sum(s.id(), year, false, LeaveType::annual);
    return new Balance(quota, used, sum(s.id(), year, true, LeaveType::annual), quota - used);
  }

  TypeBalance balance(Staff s, int year, LeaveType type) {
    if (type.annual()) {
      Balance b = balance(s, year);
      return new TypeBalance(type.label, b.quota(), b.used(), b.pending(), b.left());
    }
    Double quota = type.quota(rules);
    double used = sum(s.id(), year, false, t -> t == type);
    return new TypeBalance(type.label, quota, used, sum(s.id(), year, true, t -> t == type), quota == null ? null : quota - used);
  }

  List<TypeBalance> balances(Staff s, int year) {
    return Arrays.stream(LeaveType.values()).map(t -> balance(s, year, t)).toList();
  }

  /** "AM", "PM", "H" or empty: approved half-day leave of one person on one day. */
  String half(String staffId, LocalDate day) {
    return requests.stream().filter(r -> r.approvedLeave() && r.staffId().equals(staffId) && r.covers(day))
        .map(LeaveRequest::half).filter(h -> !h.isEmpty()).findFirst().orElse("");
  }

  /** Approved leave on one day, by Staff ID. */
  Map<String, LeaveRequest> onLeave(LocalDate day) {
    Map<String, LeaveRequest> out = new LinkedHashMap<>();
    requests.stream().filter(r -> r.approvedLeave() && r.covers(day)).forEach(r -> out.put(r.staffId(), r));
    return out;
  }
}
