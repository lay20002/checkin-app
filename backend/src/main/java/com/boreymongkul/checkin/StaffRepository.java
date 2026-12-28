package com.boreymongkul.checkin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class StaffRepository {
  private static final String COLUMNS = """
      id, name, email, annual_leave_days, role, phone, probation_end, birthday, join_date, branch, salary, dependents, pin,
      gender, marital, dept, id_card, nssf_no, active, id_photo, nssf_photo, access, day_off""";

  private final JdbcClient db;

  StaffRepository(JdbcClient db) {
    this.db = db;
  }

  List<Staff> all() {
    return db.sql("SELECT " + COLUMNS + " FROM staff ORDER BY seq").query(Staff.class).list();
  }

  String photo(String id) {
    return db.sql("SELECT photo FROM staff WHERE id = :id").param("id", id).query(String.class).optional().orElse("");
  }

  Map<String, String> photos() {
    Map<String, String> out = new HashMap<>();
    db.sql("SELECT id, photo FROM staff WHERE photo <> ''").query(rs -> {
      out.put(rs.getString("id"), rs.getString("photo"));
    });
    return out;
  }

  /** @param oldId the ID to change, or null to add a new person. Attendance, requests and payslips follow a changed ID. */
  void save(Staff s, String photo, String oldId) {
    String sql = oldId == null
        ? """
          INSERT INTO staff (id, name, email, annual_leave_days, role, phone, probation_end, photo, birthday, join_date, branch, salary, dependents,
            pin, gender, marital, dept, id_card, nssf_no, active, id_photo, nssf_photo, access, day_off)
          VALUES (:id, :name, :email, :al, :role, :phone, :probation, :photo, :birthday, :join, :branch, :salary, :dependents,
            :pin, :gender, :marital, :dept, :idCard, :nssfNo, :active, :idPhoto, :nssfPhoto, :access, :dayOff)"""
        : """
          UPDATE staff SET id = :id, name = :name, email = :email, annual_leave_days = :al, role = :role, phone = :phone,
            probation_end = :probation, photo = :photo, birthday = :birthday, join_date = :join, branch = :branch, salary = :salary,
            dependents = :dependents, pin = :pin, gender = :gender, marital = :marital, dept = :dept, id_card = :idCard, nssf_no = :nssfNo,
            active = :active, id_photo = :idPhoto, nssf_photo = :nssfPhoto, access = :access, day_off = :dayOff
          WHERE id = :oldId""";
    var q = db.sql(sql)
        .param("id", s.id()).param("name", s.name()).param("email", s.email()).param("al", s.annualLeaveDays())
        .param("role", s.role()).param("phone", s.phone()).param("probation", s.probationEnd()).param("photo", photo)
        .param("birthday", s.birthday()).param("join", s.joinDate()).param("branch", s.branch()).param("salary", s.salary())
        .param("dependents", s.dependents()).param("pin", s.pin()).param("gender", s.gender()).param("marital", s.marital())
        .param("dept", s.dept()).param("idCard", s.idCard()).param("nssfNo", s.nssfNo()).param("active", s.active())
        .param("idPhoto", s.idPhoto()).param("nssfPhoto", s.nssfPhoto()).param("access", s.access().name()).param("dayOff", s.dayOff());
    (oldId == null ? q : q.param("oldId", oldId)).update();
  }
}
