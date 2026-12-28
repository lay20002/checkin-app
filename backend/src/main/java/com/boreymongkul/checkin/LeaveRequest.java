package com.boreymongkul.checkin;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/** One row of the table "requests": leave, late, missed check-out or a day off. */
record LeaveRequest(
    long seq, String id, LocalDateTime sentAt, String staffId, String staffName, Kind kind, LeaveType leaveType,
    LocalDate fromDate, LocalDate toDate, Double days, String halfDay, LocalTime clockTime, String reason,
    Status status, String decided, String managerNote, UUID photo) {

  enum Kind {
    LEAVE("សុំច្បាប់"),
    LATE("មកយឺត"),
    MISSED_OUT("ភ្លេចចេញ"),
    DAY_OFF("ថ្ងៃឈប់");

    final String label;

    Kind(String label) {
      this.label = label;
    }
  }

  enum Status {
    WAIT_MANAGER("រង់ចាំ Manager"),
    WAIT_HR("រង់ចាំ"),
    APPROVED("អនុញ្ញាត"),
    REJECTED("មិនអនុញ្ញាត");

    final String label;

    Status(String label) {
      this.label = label;
    }

    boolean waiting() {
      return this == WAIT_MANAGER || this == WAIT_HR;
    }
  }

  boolean approvedLeave() {
    return kind == Kind.LEAVE && status == Status.APPROVED;
  }

  boolean openDayOff() {
    return kind == Kind.DAY_OFF && status != Status.REJECTED;
  }

  boolean covers(LocalDate day) {
    return !day.isBefore(fromDate) && !day.isAfter(toDate);
  }

  /** "AM", "PM", "H" (an old half day without a side) or empty for whole days. */
  String half() {
    if (kind != Kind.LEAVE) return "";
    if (halfDay != null) return halfDay;
    return leaveType == LeaveType.HALF ? "H" : "";
  }

  double daysOrZero() {
    return days == null ? 0 : days;
  }

  String typeLabel() {
    return leaveType == null ? "" : leaveType.label;
  }

  /** The page uses one field for both: AM or PM for leave, a time for the others. */
  String timeText() {
    return halfDay != null ? halfDay : Text.hm(clockTime);
  }
}
