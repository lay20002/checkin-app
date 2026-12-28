package com.boreymongkul.checkin;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PayrollRepository {
  /** One saved row. The numbers are kept as they were on the day it was saved. */
  record Saved(String month, String staffId, String staffName, String role, double salary, int workDays, double absent, double lateMin,
      double absentDed, double lateDed, double allowance, double bonus, double th13, double gross, double nssf, double nssfKhr, int dependents,
      double taxBase, double taxKhr, double tax, double other, double net, double netKhr, double rate, boolean issued, String note, LocalDateTime updatedAt) {}

  private static final String SELECT = """
      SELECT month, staff_id, staff_name, role, salary, work_days, absent, late_min, absent_ded, late_ded, allowance, bonus, th13, gross,
        nssf, nssf_khr, dependents, tax_base, tax_khr, tax, other, net, net_khr, rate, issued, note, updated_at
      FROM payroll WHERE\s""";

  private final JdbcClient db;

  PayrollRepository(JdbcClient db) {
    this.db = db;
  }

  List<Saved> month(String month) {
    return db.sql(SELECT + "month = :month ORDER BY seq").param("month", month).query(Saved.class).list();
  }

  /** The last 12 months that were issued to this person, newest first. */
  List<Saved> issuedTo(String staffId) {
    return db.sql(SELECT + "staff_id = :id AND issued ORDER BY month DESC LIMIT 12").param("id", staffId).query(Saved.class).list();
  }

  void replace(String month, List<Saved> rows) {
    db.sql("DELETE FROM payroll WHERE month = :month").param("month", month).update();
    for (Saved x : rows) {
      db.sql("""
              INSERT INTO payroll (month, staff_id, staff_name, role, salary, work_days, absent, late_min, absent_ded, late_ded, allowance, bonus,
                th13, gross, nssf, nssf_khr, dependents, tax_base, tax_khr, tax, other, net, net_khr, rate, issued, note, updated_at)
              VALUES (:month, :staffId, :staffName, :role, :salary, :workDays, :absent, :lateMin, :absentDed, :lateDed, :allowance, :bonus,
                :th13, :gross, :nssf, :nssfKhr, :dependents, :taxBase, :taxKhr, :tax, :other, :net, :netKhr, :rate, :issued, :note, :updatedAt)""")
          .paramSource(x).update();
    }
  }
}
