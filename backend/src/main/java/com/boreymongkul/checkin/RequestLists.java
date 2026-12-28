package com.boreymongkul.checkin;

import static com.boreymongkul.checkin.LeaveRequest.Status.WAIT_HR;
import static com.boreymongkul.checkin.LeaveRequest.Status.WAIT_MANAGER;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/** The lists of requests that Manager, HR and Admin see. */
@Component
class RequestLists {
  record Left(double left, double quota, String type) {}

  /** One request, in the words and with the field names the pages use. */
  record Item(String id, String sent, String staffId, String name, String kind, String type, LocalDate from, LocalDate to, String days,
      String time, String reason, String status, String decided, String photo, String manager, Left balance) {}

  record Waiting(List<Item> pending, List<Item> recent) {}

  record HrList(List<Item> pending, long waitingMgr, List<Item> recent) {}

  record DayOff(String id, String staffId, String name, String dept, LocalDate date, String status, String by) {}

  record Person(String id, String name, String dept) {}

  record DaysOff(int max, List<DayOff> list, List<Person> staff) {}

  record TeamDayOff(String name, LocalDate date, String status, boolean me) {}

  private final PhotoStore photos;
  private final SettingsRepository settings;

  RequestLists(PhotoStore photos, SettingsRepository settings) {
    this.photos = photos;
    this.settings = settings;
  }

  private Item item(Company company, LeaveRequest r) {
    Left left = null;
    if (r.kind() == LeaveRequest.Kind.LEAVE && r.status().waiting()) {
      var b = company.balance(company.byId(r.staffId()), r.fromDate().getYear(), r.leaveType());
      if (b.quota() != null) left = new Left(b.left(), b.quota(), r.leaveType().annual() ? null : b.type());
    }
    return new Item(r.id(), Text.stamp(r.sentAt()), r.staffId(), r.staffName(), r.kind().label, r.typeLabel(), r.fromDate(), r.toDate(),
        Text.number(r.days()), r.timeText(), r.reason(), r.status().label, r.decided(), photos.link(r.photo()), r.managerNote(), left);
  }

  /** Everything that waits, and the last 40 that were decided. Newest first. */
  Waiting forAdmin(Company company) {
    var all = company.requests.reversed();
    return new Waiting(
        all.stream().filter(r -> r.status().waiting()).map(r -> item(company, r)).toList(),
        all.stream().filter(r -> !r.status().waiting()).limit(40).map(r -> item(company, r)).toList());
  }

  HrList forHr(Company company, Staff me) {
    var all = company.requests.reversed();
    return new HrList(
        all.stream().filter(r -> r.status() == WAIT_HR && !r.staffId().equals(me.id())).map(r -> item(company, r)).toList(),
        all.stream().filter(r -> r.status() == WAIT_MANAGER && r.kind() != LeaveRequest.Kind.DAY_OFF).count(),
        all.stream().filter(r -> !r.status().waiting()).limit(15).map(r -> item(company, r)).toList());
  }

  Waiting forManager(Company company, Staff me) {
    var team = company.requests.reversed().stream().filter(r -> RequestService.inTeam(company, me, r)).toList();
    return new Waiting(
        team.stream().filter(r -> r.status() == WAIT_MANAGER).map(r -> item(company, r)).toList(),
        team.stream().filter(r -> r.status() != WAIT_MANAGER && !r.managerNote().isEmpty()).limit(10).map(r -> item(company, r)).toList());
  }

  private static List<LeaveRequest> daysOffFromThisWeek(Company company) {
    LocalDate from = Company.weekStart(company.today);
    return company.requests.stream().filter(r -> r.openDayOff() && !r.fromDate().isBefore(from))
        .sorted(Comparator.comparing(LeaveRequest::fromDate)).toList();
  }

  /** Admin: who is off on which day, and who may be given a day off. */
  DaysOff daysOff(Company company) {
    return new DaysOff(settings.offMax(),
        daysOffFromThisWeek(company).stream().map(r -> new DayOff(r.id(), r.staffId(), r.staffName(), company.deptOf(r), r.fromDate(), r.status().label,
            r.status() != LeaveRequest.Status.APPROVED ? "" : r.managerNote().isEmpty() ? r.decided() : r.managerNote().replaceFirst("^✅ ", ""))).toList(),
        company.active().stream().filter(Staff::flex).map(s -> new Person(s.id(), s.name(), s.dept())).toList());
  }

  /** Staff: names, days and status only, for their own department. */
  List<TeamDayOff> teamDaysOff(Company company, Staff me) {
    if (!me.flex()) return List.of();
    return daysOffFromThisWeek(company).stream().filter(r -> Text.same(company.deptOf(r), me.dept()))
        .map(r -> new TeamDayOff(r.staffName(), r.fromDate(), r.status().label, r.staffId().equals(me.id()))).toList();
  }
}
