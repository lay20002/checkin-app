package com.boreymongkul.checkin;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AttendanceRepository {
  private static final String SELECT = """
      SELECT id, staff_id, staff_name, work_date, type, clock_time, status, lat, lng, distance_m, edit_note, deleted
      FROM attendance WHERE\s""";

  private final JdbcClient db;

  AttendanceRepository(JdbcClient db) {
    this.db = db;
  }

  /** Everyone, both dates included. Rows that HR removed are in the list too, marked as deleted. */
  List<Punch> between(LocalDate from, LocalDate to) {
    return db.sql(SELECT + "work_date BETWEEN :from AND :to ORDER BY id").param("from", from).param("to", to).query(Punch.class).list();
  }

  List<Punch> between(String staffId, LocalDate from, LocalDate to) {
    return db.sql(SELECT + "staff_id = :id AND work_date BETWEEN :from AND :to ORDER BY id")
        .param("id", staffId).param("from", from).param("to", to).query(Punch.class).list();
  }

  /** The last days on which this person has a row. */
  List<Punch> lastDays(String staffId, int days) {
    return db.sql(SELECT + """
            staff_id = :id AND work_date IN
              (SELECT DISTINCT work_date FROM attendance WHERE staff_id = :id ORDER BY work_date DESC LIMIT :days)
            ORDER BY work_date DESC, id""").param("id", staffId).param("days", days).query(Punch.class).list();
  }

  Optional<Punch> find(String staffId, LocalDate date, Punch.Type type) {
    return db.sql(SELECT + "staff_id = :id AND work_date = :date AND type = :type AND NOT deleted")
        .param("id", staffId).param("date", date).param("type", type.name()).query(Punch.class).optional();
  }

  /** Returns false when another tap already saved this one. The database decides. */
  boolean add(Staff staff, LocalDate date, Punch.Type type, LocalTime time, String status, Double lat, Double lng, Long distance, String editNote) {
    return db.sql("""
            INSERT INTO attendance (staff_id, staff_name, work_date, type, clock_time, status, lat, lng, distance_m, edit_note)
            VALUES (:id, :name, :date, :type, :time, :status, :lat, :lng, :distance, :note)
            ON CONFLICT (staff_id, work_date, type) WHERE NOT deleted DO NOTHING""")
        .param("id", staff.id()).param("name", staff.name()).param("date", date).param("type", type.name()).param("time", time)
        .param("status", status).param("lat", lat).param("lng", lng).param("distance", distance).param("note", editNote)
        .update() == 1;
  }

  void correct(long id, String staffName, LocalTime time, String status, String note) {
    db.sql("UPDATE attendance SET staff_name = :name, clock_time = :time, status = :status, edit_note = :note WHERE id = :id")
        .param("name", staffName).param("time", time).param("status", status).param("note", note).param("id", id).update();
  }

  void remove(long id, String note) {
    db.sql("UPDATE attendance SET deleted = true, edit_note = :note WHERE id = :id").param("note", note).param("id", id).update();
  }
}
