package com.boreymongkul.checkin;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class RequestRepository {
  private final JdbcClient db;

  RequestRepository(JdbcClient db) {
    this.db = db;
  }

  /** Oldest first. */
  List<LeaveRequest> all() {
    return db.sql("""
            SELECT seq, id, sent_at, staff_id, staff_name, kind, leave_type, from_date, to_date, days, half_day, clock_time,
              reason, status, decided, manager_note, photo
            FROM requests ORDER BY seq""").query(LeaveRequest.class).list();
  }

  void add(LeaveRequest r) {
    db.sql("""
            INSERT INTO requests (id, sent_at, staff_id, staff_name, kind, leave_type, from_date, to_date, days, half_day, clock_time,
              reason, status, decided, manager_note, photo)
            VALUES (:id, :sent, :staffId, :name, :kind, :type, :from, :to, :days, :half, :time, :reason, :status, :decided, :manager, :photo)""")
        .param("id", r.id()).param("sent", r.sentAt()).param("staffId", r.staffId()).param("name", r.staffName())
        .param("kind", r.kind().name()).param("type", r.leaveType() == null ? null : r.leaveType().name())
        .param("from", r.fromDate()).param("to", r.toDate()).param("days", r.days()).param("half", r.halfDay()).param("time", r.clockTime())
        .param("reason", r.reason()).param("status", r.status().name()).param("decided", r.decided()).param("manager", r.managerNote())
        .param("photo", r.photo()).update();
  }

  void decide(String id, LeaveRequest.Status status, String decided) {
    db.sql("UPDATE requests SET status = :status, decided = :decided WHERE id = :id")
        .param("status", status.name()).param("decided", decided).param("id", id).update();
  }

  void managerNote(String id, String note) {
    db.sql("UPDATE requests SET manager_note = :note WHERE id = :id").param("note", note).param("id", id).update();
  }
}
