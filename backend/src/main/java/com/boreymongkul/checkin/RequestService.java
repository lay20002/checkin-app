package com.boreymongkul.checkin;

import static com.boreymongkul.checkin.LeaveRequest.Kind.DAY_OFF;
import static com.boreymongkul.checkin.LeaveRequest.Kind.LATE;
import static com.boreymongkul.checkin.LeaveRequest.Kind.LEAVE;
import static com.boreymongkul.checkin.LeaveRequest.Kind.MISSED_OUT;
import static com.boreymongkul.checkin.LeaveRequest.Status.APPROVED;
import static com.boreymongkul.checkin.LeaveRequest.Status.REJECTED;
import static com.boreymongkul.checkin.LeaveRequest.Status.WAIT_HR;
import static com.boreymongkul.checkin.LeaveRequest.Status.WAIT_MANAGER;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Leave, late notice, missed check-out and days off: sending, and approving by Manager, then HR or Admin.
 * In Code.gs: submitRequest_(), managerDecide_(), decideRow_() and the week-off functions.
 */
@Service
class RequestService {
  /** What the form sends. Only some fields are filled, it depends on the kind. */
  record Form(String type, String from, String to, String part, String date, String time, String reason, String photo) {}

  record Sent(String name, String message) {}

  record Missed(LocalDate date, String in) {}

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final DateTimeFormatter ID_TIME = DateTimeFormatter.ofPattern("yyMMddHHmmss");

  private final CompanyLoader companies;
  private final RequestRepository requests;
  private final AttendanceRepository attendance;
  private final AttendanceService attendanceService;
  private final SettingsRepository settings;
  private final PhotoStore photos;
  private final WriteLock lock;

  RequestService(CompanyLoader companies, RequestRepository requests, AttendanceRepository attendance, AttendanceService attendanceService,
      SettingsRepository settings, PhotoStore photos, WriteLock lock) {
    this.companies = companies;
    this.requests = requests;
    this.attendance = attendance;
    this.attendanceService = attendanceService;
    this.settings = settings;
    this.photos = photos;
    this.lock = lock;
  }

  // ==================== sending ====================

  /** What the four kinds of request have in common once the form is checked. */
  private record Draft(LeaveRequest.Kind kind, LeaveType type, LocalDate from, LocalDate to, Double days, String half, LocalTime time, String reason) {}

  Sent submit(String staffId, String kind, Form form) {
    return lock.run(() -> {
      var company = companies.load();
      Staff s = company.byId(staffId);
      Draft d = switch (kind == null ? "" : kind) {
        case "leave" -> leave(company, s, form);
        case "late" -> late(form);
        case "fixout" -> missedOut(company, s, form);
        case "off" -> dayOff(company, s, form);
        default -> throw new RuleException("ប្រភេទមិនត្រឹមត្រូវ");
      };
      Staff manager = company.managerOf(s.dept());
      if (manager != null && manager.id().equals(s.id())) manager = null; // a Manager's own request goes straight to HR
      UUID photo = Text.text(form.photo()).isEmpty() ? null : photos.save(form.photo());
      LocalDateTime now = companies.now();
      requests.add(new LeaveRequest(0, newId(now), now, s.id(), s.name(), d.kind, d.type, d.from, d.to, d.days, d.half, d.time,
          d.reason, manager == null ? WAIT_HR : WAIT_MANAGER, "", "", photo));
      String sent = switch (d.kind) {
        case LEAVE -> "បានផ្ញើសំណើសុំច្បាប់";
        case DAY_OFF -> "បានផ្ញើសំណើថ្ងៃឈប់";
        case MISSED_OUT -> "បានផ្ញើសំណើកែម៉ោងចេញ";
        case LATE -> "បានជូនដំណឹងថានឹងមកយឺត";
      };
      return new Sent(s.name(), sent + (manager == null ? " ទៅ HR"
          : " ទៅ Manager (" + manager.name() + ")" + (d.kind == DAY_OFF ? "" : " រួចបន្តទៅ HR")));
    });
  }

  private static String newId(LocalDateTime now) {
    return "R" + now.format(ID_TIME) + (1000 + RANDOM.nextInt(9000));
  }

  private static String reason(Form f, String otherwise) {
    String reason = Text.clean(f.reason());
    if (!reason.isEmpty()) return reason;
    if (otherwise == null) throw new RuleException("សូមសរសេរមូលហេតុ");
    return otherwise;
  }

  private Draft leave(Company company, Staff s, Form f) {
    String reason = reason(f, null);
    LeaveType type = LeaveType.CAN_REQUEST.stream().filter(t -> t.label.equals(f.type())).findFirst()
        .orElseThrow(() -> new RuleException("សូមជ្រើសប្រភេទច្បាប់"));
    if (s.onProbation(company.today) && type.blockedOnProbation()) {
      throw new RuleException("អ្នកកំពុងស្ថិតក្នុងរយៈពេលសាកល្បង (ដល់ " + s.probationEnd() + ") មិនទាន់មាន" + type.label + "ទេ");
    }
    LocalDate from = Text.needDate(f.from(), "សូមជ្រើសថ្ងៃចាប់ផ្តើម");
    LocalDate to = Text.date(f.to(), "សូមជ្រើសថ្ងៃបញ្ចប់");
    if (to == null) to = from;
    if (to.isBefore(from)) throw new RuleException("ថ្ងៃបញ្ចប់ត្រូវនៅក្រោយថ្ងៃចាប់ផ្តើម");
    String half = "AM".equals(f.part()) || "PM".equals(f.part()) ? f.part() : null;
    if (half != null) to = from; // half a day is always one date
    double days = company.workDays(s, from, to) * (half == null ? 1 : 0.5);
    if (days <= 0) throw new RuleException("ថ្ងៃដែលជ្រើស ជាថ្ងៃឈប់របស់អ្នក មិនមែនថ្ងៃធ្វើការទេ");
    if (type.quota(company.rules) != null) {
      var b = company.balance(s, from.getYear(), type);
      double free = b.left() - b.pending();
      if (days > free) {
        throw new RuleException(type.label + " នៅសល់តែ " + Text.number(Math.max(0, free)) + " ថ្ងៃ (អ្នកសុំ " + Text.number(days) + " ថ្ងៃ)");
      }
    }
    return new Draft(LEAVE, type, from, to, days, half, null, reason);
  }

  private static Draft late(Form f) {
    String reason = reason(f, null);
    LocalDate date = Text.needDate(f.date(), "សូមជ្រើសថ្ងៃ");
    LocalTime time = Text.time(f.time(), "សូមជ្រើសម៉ោងដែលនឹងមកដល់");
    if (time == null) throw new RuleException("សូមជ្រើសម៉ោងដែលនឹងមកដល់");
    return new Draft(LATE, null, date, date, null, null, time, reason);
  }

  private Draft missedOut(Company company, Staff s, Form f) {
    String reason = reason(f, "ភ្លេច Check-out");
    LocalTime time = Text.time(f.time(), "សូមជ្រើសម៉ោងចេញ");
    if (time == null) throw new RuleException("សូមជ្រើសម៉ោងចេញ");
    Missed missed = missed(company, s).stream().filter(m -> m.date().toString().equals(f.date())).findFirst()
        .orElseThrow(() -> new RuleException("ថ្ងៃនោះមិនត្រូវកែទេ (មាន Check-out ឬសំណើរួចហើយ)"));
    if (Text.hm(time).compareTo(missed.in()) <= 0) throw new RuleException("ម៉ោងចេញត្រូវនៅក្រោយម៉ោងចូល (" + missed.in() + ")");
    return new Draft(MISSED_OUT, null, missed.date(), missed.date(), null, null, time, reason);
  }

  private Draft dayOff(Company company, Staff s, Form f) {
    String reason = reason(f, "ថ្ងៃឈប់ប្រចាំសប្តាហ៍");
    if (!s.flex()) throw new RuleException("សម្រាប់តែផ្នែក Sales, Engineering, QS");
    LocalDate date = Text.needDate(f.date(), "សូមជ្រើសថ្ងៃ");
    if (date.isBefore(company.today)) throw new RuleException("សូមជ្រើសថ្ងៃចាប់ពីថ្ងៃនេះទៅ");
    if (company.holidays.containsKey(date)) throw new RuleException("ថ្ងៃនោះជាថ្ងៃបុណ្យស្រាប់ហើយ");
    sameWeek(company, s, date).stream().findFirst().ifPresent(r -> {
      throw new RuleException("សប្តាហ៍នោះ អ្នកមានសំណើថ្ងៃឈប់ហើយ (" + r.fromDate() + " · " + r.status().label + ")");
    });
    int max = settings.offMax();
    long taken = company.requests.stream()
        .filter(r -> r.openDayOff() && r.fromDate().equals(date) && !r.staffId().equals(s.id()) && Text.same(company.deptOf(r), s.dept()))
        .map(LeaveRequest::staffId).distinct().count();
    if (max > 0 && taken >= max) {
      throw new RuleException("ថ្ងៃ " + date + " ផ្នែករបស់អ្នកមានអ្នកឈប់ " + taken + " នាក់ហើយ (អតិបរមា " + max + " នាក់)។ សូមជ្រើសថ្ងៃផ្សេង");
    }
    return new Draft(DAY_OFF, null, date, date, null, null, null, reason);
  }

  private static List<LeaveRequest> sameWeek(Company company, Staff s, LocalDate date) {
    return company.requests.stream()
        .filter(r -> r.openDayOff() && r.staffId().equals(s.id()) && Company.weekStart(r.fromDate()).equals(Company.weekStart(date))).toList();
  }

  /** Days in the last week with a check-in, no check-out, and no request to correct it. */
  List<Missed> missed(Company company, Staff s) {
    var ins = new TreeMap<LocalDate, String>();
    var done = new ArrayList<LocalDate>();
    for (Punch p : attendance.between(s.id(), company.today.minusDays(7), company.today.minusDays(1))) {
      if (p.deleted()) continue;
      if (p.type() == Punch.Type.IN) ins.put(p.workDate(), p.hm()); else done.add(p.workDate());
    }
    company.requests.stream().filter(r -> r.kind() == MISSED_OUT && r.staffId().equals(s.id()) && r.status() != REJECTED)
        .forEach(r -> done.add(r.fromDate()));
    done.forEach(ins::remove);
    return ins.entrySet().stream().map(e -> new Missed(e.getKey(), e.getValue())).toList();
  }

  // ==================== own day off ====================

  /** Staff may cancel a later day, or today while it is not approved yet. */
  static boolean canCancel(LeaveRequest r, LocalDate today) {
    return r.openDayOff() && (r.fromDate().isAfter(today) || (r.fromDate().equals(today) && r.status() != APPROVED));
  }

  LocalDate cancelDayOff(String staffId, String requestId) {
    return lock.run(() -> {
      var company = companies.load();
      LeaveRequest r = company.requests.stream()
          .filter(x -> x.id().equals(requestId) && x.kind() == DAY_OFF && x.staffId().equals(staffId)).findFirst().orElseThrow(RequestService::notFound);
      if (!canCancel(r, company.today)) throw new RuleException(CONFLICT, "សំណើនេះបោះបង់មិនបានទេ។ សូមទាក់ទង Admin");
      requests.decide(r.id(), REJECTED, Text.stamp(companies.now()) + " · បុគ្គលិកបោះបង់");
      return r.fromDate();
    });
  }

  // ==================== approving ====================

  /** Manager: yes sends it on to HR (a day off is finished here). No is final. */
  String managerDecide(String managerId, String requestId, boolean yes, String noteText) {
    return lock.run(() -> {
      var company = companies.load();
      Staff me = company.byId(managerId);
      LeaveRequest r = company.requests.stream()
          .filter(x -> x.id().equals(requestId) && x.status() == WAIT_MANAGER && inTeam(company, me, x)).findFirst()
          .orElseThrow(() -> new RuleException(CONFLICT, "សំណើនេះមិនមែនរបស់ក្រុមអ្នក ឬបានសម្រេចរួចហើយ"));
      LocalDateTime now = companies.now();
      String note = Text.withNote(Text.clean(noteText)), when = Text.stamp(now);
      String who = "Manager " + me.name() + " (" + company.deptOf(r) + ")";
      requests.managerNote(r.id(), (yes ? "✅ " : "❌ ") + who + " " + when + note);
      String answer;
      if (!yes) {
        requests.decide(r.id(), REJECTED, when + " (" + who + ")" + note);
        answer = REJECTED.label;
      } else if (r.kind() == DAY_OFF) {
        requests.decide(r.id(), APPROVED, when + " · " + who + note);
        answer = APPROVED.label;
      } else {
        requests.decide(r.id(), WAIT_HR, "");
        answer = "អនុញ្ញាត (បានបញ្ជូនទៅ HR)";
      }
      logDecision(now, "Manager " + me.name() + " (" + me.id() + ")", r, yes, noteText);
      return answer;
    });
  }

  static boolean inTeam(Company company, Staff manager, LeaveRequest r) {
    return !Text.norm(manager.manages()).isEmpty() && !r.staffId().equals(manager.id()) && Text.same(company.deptOf(r), manager.manages());
  }

  /** HR in the Staff app: only what the Manager already approved, and never their own request. */
  String hrDecide(String hrId, String requestId, boolean yes, String note) {
    return lock.run(() -> {
      var company = companies.load();
      Staff me = company.byId(hrId);
      needHr(me);
      LeaveRequest r = find(company, requestId);
      if (r.status() == WAIT_MANAGER) throw new RuleException(CONFLICT, "សំណើនេះកំពុងរង់ចាំ Manager អនុញ្ញាតជាមុនសិន");
      if (r.staffId().equals(me.id())) throw new RuleException(FORBIDDEN, "មិនអាចអនុញ្ញាតសំណើរបស់ខ្លួនឯងបានទេ");
      return decide(company, r, yes, note, "HR " + me.name(), "HR " + me.name() + " (" + me.id() + ")");
    });
  }

  static void needHr(Staff s) {
    if (s.access() != Access.HR) throw new RuleException(FORBIDDEN, "អ្នកមិនមែនជា HR ទេ");
  }

  /** Admin may decide everything that is waiting, also before the Manager. */
  String adminDecide(AdminUser admin, String requestId, boolean yes, String note) {
    return lock.run(() -> {
      var company = companies.load();
      return decide(company, find(company, requestId), yes, note, "Admin " + admin.name(), admin.signature());
    });
  }

  private String decide(Company company, LeaveRequest r, boolean yes, String noteText, String who, String logName) {
    if (!r.status().waiting()) throw new RuleException(CONFLICT, "សំណើនេះបានសម្រេចរួចហើយ: " + r.status().label);
    LocalDateTime now = companies.now();
    if (yes && r.kind() == MISSED_OUT) attendanceService.addMissedOut(company, r, now);
    LeaveRequest.Status status = yes ? APPROVED : REJECTED;
    requests.decide(r.id(), status, Text.stamp(now) + " · " + who + Text.withNote(Text.clean(noteText)));
    logDecision(now, logName, r, yes, noteText);
    return status.label;
  }

  private void logDecision(LocalDateTime now, String who, LeaveRequest r, boolean yes, String noteText) {
    String note = Text.text(noteText);
    settings.log(now, who, yes ? "អនុញ្ញាតសំណើ" : "មិនអនុញ្ញាតសំណើ", r.staffName() + " (" + r.staffId() + ") · " + r.kind().label
        + (r.leaveType() == null ? "" : " " + r.typeLabel()) + " · " + r.fromDate() + (note.isEmpty() ? "" : " · " + note));
  }

  private static LeaveRequest find(Company company, String requestId) {
    return company.requests.stream().filter(r -> r.id().equals(requestId)).findFirst().orElseThrow(RequestService::notFound);
  }

  private static RuleException notFound() {
    return new RuleException(NOT_FOUND, "រកមិនឃើញសំណើនេះទេ");
  }

  // ==================== days off, set by Admin ====================

  record DayOffSet(String name, LocalDate date) {}

  /** Replaces any other day off in the same week. */
  DayOffSet setDayOff(AdminUser admin, String staffId, String dateText) {
    LocalDate date = Text.needDate(dateText, "សូមជ្រើសថ្ងៃ");
    return lock.run(() -> {
      var company = companies.load();
      Staff s = company.staff.stream().filter(x -> Text.same(x.id(), staffId)).findFirst().orElse(null);
      if (s == null || !s.flex()) throw new RuleException("សម្រាប់តែផ្នែក Sales, Engineering, QS");
      if (company.holidays.containsKey(date)) throw new RuleException("ថ្ងៃនោះជាថ្ងៃបុណ្យ");
      LocalDateTime now = companies.now();
      String decided = Text.stamp(now) + " · Admin " + admin.name();
      sameWeek(company, s, date).forEach(r -> requests.decide(r.id(), REJECTED, decided + " - ប្តូរថ្ងៃ"));
      requests.add(new LeaveRequest(0, newId(now), now, s.id(), s.name(), DAY_OFF, null, date, date, null, null, null,
          "Admin កំណត់", APPROVED, decided, "", null));
      settings.log(now, admin.signature(), "កំណត់ថ្ងៃឈប់", s.name() + " (" + s.id() + ") · " + date);
      return new DayOffSet(s.name(), date);
    });
  }

  void removeDayOff(AdminUser admin, String requestId) {
    lock.run(() -> {
      LeaveRequest r = companies.load().requests.stream().filter(x -> x.id().equals(requestId) && x.kind() == DAY_OFF).findFirst()
          .orElseThrow(() -> new RuleException(NOT_FOUND, "រកមិនឃើញ"));
      LocalDateTime now = companies.now();
      requests.decide(r.id(), REJECTED, Text.stamp(now) + " · Admin " + admin.name() + " - លុប");
      settings.log(now, admin.signature(), "លុបថ្ងៃឈប់", r.staffName() + " (" + r.staffId() + ") · " + r.fromDate());
      return true;
    });
  }
}
