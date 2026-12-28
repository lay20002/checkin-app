package com.boreymongkul.checkin;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Check-in, check-out, and corrections by HR. In Code.gs: record_(), writeOut_() and adminEditAttendance(). */
@Service
class AttendanceService {
  record Result(String name, String label, String time, String status) {}

  record Corrected(String inStatus, String outStatus) {}

  private final CompanyLoader companies;
  private final StaffSignIn signIn;
  private final AttendanceRepository attendance;
  private final SettingsRepository settings;
  private final StatusRule statusRule;
  private final WriteLock lock;

  AttendanceService(CompanyLoader companies, StaffSignIn signIn, AttendanceRepository attendance, SettingsRepository settings,
      StatusRule statusRule, WriteLock lock) {
    this.companies = companies;
    this.signIn = signIn;
    this.attendance = attendance;
    this.settings = settings;
    this.statusRule = statusRule;
    this.lock = lock;
  }

  Result record(Punch.Type type, String token, Double lat, Double lng) {
    // 1. Who is it?
    var company = companies.load();
    var staff = signIn.session(company, token);

    // 2. Are they at the office?
    if (lat == null || lng == null || !Double.isFinite(lat) || !Double.isFinite(lng)) {
      throw new RuleException("សូមបើក Location (GPS) នៅលើទូរស័ព្ទ ហើយចុច Allow រួចសាកម្តងទៀត");
    }
    var office = OfficeRule.check(settings.offices(), staff.branch(), lat, lng);
    if (!office.allowed()) {
      throw new RuleException(FORBIDDEN, "អ្នកនៅឆ្ងាយពីការិយាល័យ " + office.office() + " " + office.distanceM()
          + " ម៉ែត្រ។ សូម check-in នៅការិយាល័យ");
    }

    // 3. Did they already do it today?
    LocalDateTime now = companies.now();
    LocalDate date = now.toLocalDate();
    LocalTime time = now.toLocalTime();
    var saved = alreadySaved(staff, date, type, time);
    if (saved.isPresent()) return saved.get();
    if (type == Punch.Type.OUT && attendance.find(staff.id(), date, Punch.Type.IN).isEmpty()) {
      throw new RuleException(CONFLICT, "សូម Check-in ជាមុនសិន");
    }

    // 4. On time, late or early? Then save. If two taps arrive together, the database keeps one.
    String status = statusRule.decide(type, time, company.holidays.get(date), company.half(staff.id(), date));
    if (!attendance.add(staff, date, type, time, status, lat, lng, office.distanceM(), "")) {
      return alreadySaved(staff, date, type, time).orElseThrow();
    }
    return new Result(staff.name(), type.label, Text.hm(time), status);
  }

  /** The phone may send the same tap again. Within 5 minutes that is fine; later it is a second check-in. */
  private Optional<Result> alreadySaved(Staff staff, LocalDate date, Punch.Type type, LocalTime time) {
    return attendance.find(staff.id(), date, type).map(had -> {
      long age = Duration.between(had.clockTime(), time).toSeconds();
      if (age >= -60 && age <= 300) return new Result(staff.name(), type.label, had.hm(), had.status());
      throw new RuleException(CONFLICT, staff.name() + " បាន " + type.label + " រួចហើយថ្ងៃនេះ នៅម៉ោង "
          + had.clockTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
    });
  }

  /** An approved "forgot to check out" request adds the check-out. Call it inside the write lock. */
  void addMissedOut(Company company, LeaveRequest r, LocalDateTime now) {
    LocalDate date = r.fromDate();
    if (attendance.find(r.staffId(), date, Punch.Type.OUT).isPresent()) return; // HR already corrected it by hand
    if (attendance.find(r.staffId(), date, Punch.Type.IN).isEmpty()) {
      throw new RuleException(CONFLICT, "ថ្ងៃ " + date + " គ្មាន Check-in ទេ សូមកែក្នុងទំព័រវត្តមាន");
    }
    String status = statusRule.decide(Punch.Type.OUT, r.clockTime(), company.holidays.get(date), company.half(r.staffId(), date));
    attendance.add(company.byId(r.staffId()), date, Punch.Type.OUT, r.clockTime(), status, null, null, null, "កែតាមសំណើ " + Text.stamp(now));
  }

  /** HR sets the times of one day. An empty time removes it. excuse = do not count as late. */
  Corrected correct(String by, String dateText, String staffId, String inText, String outText, boolean excuse, String noteText) {
    LocalDate date = Text.needDate(dateText, "កាលបរិច្ឆេទមិនត្រឹមត្រូវ");
    LocalTime in = Text.time(inText, "ម៉ោងចូលមិនត្រឹមត្រូវ"), out = Text.time(outText, "ម៉ោងចេញមិនត្រឹមត្រូវ");
    if (out != null && in == null) throw new RuleException("សូមដាក់ម៉ោងចូលផង");
    if (in != null && out != null && !out.isAfter(in)) throw new RuleException("ម៉ោងចេញត្រូវនៅក្រោយម៉ោងចូល");
    String note = Text.clean(noteText);
    return lock.run(() -> {
      var company = companies.load();
      Staff s = company.find(staffId);
      if (s == null) throw new RuleException("រកមិនឃើញបុគ្គលិក");
      LocalDateTime now = companies.now();
      String stamp = "HR កែ " + Text.stamp(now) + (note.isEmpty() ? "" : ": " + note);
      String holiday = company.holidays.get(date);
      String inStatus = in == null ? "" : excuse && holiday == null ? StatusRule.ON_TIME : statusRule.decide(Punch.Type.IN, in, holiday, "");
      String outStatus = out == null ? "" : statusRule.decide(Punch.Type.OUT, out, holiday, "");
      String was = put(s, date, Punch.Type.IN, in, inStatus, stamp) + "-" + put(s, date, Punch.Type.OUT, out, outStatus, stamp);
      settings.log(now, by, "កែវត្តមាន", s.name() + " (" + s.id() + ") · " + date + " · " + was + " → "
          + (in == null ? "--" : Text.hm(in)) + "-" + (out == null ? "--" : Text.hm(out))
          + (excuse ? " · មិនរាប់ថាយឺត" : "") + (note.isEmpty() ? "" : " · " + note));
      return new Corrected(inStatus, outStatus);
    });
  }

  /** Returns the time that was there before. */
  private String put(Staff s, LocalDate date, Punch.Type type, LocalTime time, String status, String stamp) {
    var old = attendance.find(s.id(), date, type);
    if (time == null) {
      old.ifPresent(p -> attendance.remove(p.id(), stamp));
    } else if (old.isPresent()) {
      attendance.correct(old.get().id(), s.name(), time, status, stamp);
    } else {
      attendance.add(s, date, type, time, status, null, null, null, stamp);
    }
    return old.map(Punch::hm).orElse("គ្មាន");
  }
}
