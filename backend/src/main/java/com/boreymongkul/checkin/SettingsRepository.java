package com.boreymongkul.checkin;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The small tables: switches, holidays, projects (offices) and the log of changes. */
@Repository
class SettingsRepository {
  record Change(LocalDateTime at, String who, String action, String detail) {}

  private final JdbcClient db;
  private final CompanyRules rules;

  SettingsRepository(JdbcClient db, CompanyRules rules) {
    this.db = db;
    this.rules = rules;
  }

  // ---------- switches ----------
  private String get(String key, String otherwise) {
    return db.sql("SELECT value FROM settings WHERE key = :key").param("key", key).query(String.class).optional().orElse(otherwise);
  }

  private void set(String key, String value) {
    db.sql("INSERT INTO settings (key, value) VALUES (:key, :value) ON CONFLICT (key) DO UPDATE SET value = excluded.value")
        .param("key", key).param("value", value).update();
  }

  /** Must staff type a PIN to sign in? */
  boolean loginPin() {
    return get("LOGIN_PIN_ON", "1").equals("1");
  }

  void setLoginPin(boolean on) {
    set("LOGIN_PIN_ON", on ? "1" : "0");
  }

  /** How many people of one department may be off on the same day. 0 = no limit. */
  int offMax() {
    return Integer.parseInt(get("OFF_MAX", String.valueOf(rules.offMaxPerDay())));
  }

  void setOffMax(int n) {
    set("OFF_MAX", String.valueOf(n));
  }

  // ---------- holidays ----------
  Map<LocalDate, String> holidays() {
    Map<LocalDate, String> out = new TreeMap<>();
    db.sql("SELECT holiday_date, name FROM holidays").query(rs -> {
      out.put(rs.getObject("holiday_date", LocalDate.class), rs.getString("name"));
    });
    return out;
  }

  // ---------- projects ----------
  List<OfficeRule.Office> offices() {
    var list = db.sql("SELECT name, lat, lng, radius_m FROM offices ORDER BY seq").query(OfficeRule.Office.class).list();
    // Nothing saved: the company office from application.yml
    return list.isEmpty() ? List.of(new OfficeRule.Office("ការិយាល័យ", rules.officeLat(), rules.officeLng(), rules.maxDistanceM())) : list;
  }

  /** @param oldName the project to change, or empty to add one */
  void saveOffice(OfficeRule.Office o, String oldName) {
    if (!o.name().equalsIgnoreCase(oldName) && count(o.name()) > 0) throw new RuleException("មានគម្រោងឈ្មោះ " + o.name() + " រួចហើយ");
    if (!oldName.isEmpty() && count(oldName) == 0) throw new RuleException("រកមិនឃើញគម្រោង " + oldName);
    db.sql(oldName.isEmpty()
            ? "INSERT INTO offices (name, lat, lng, radius_m) VALUES (:name, :lat, :lng, :radius)"
            : "UPDATE offices SET name = :name, lat = :lat, lng = :lng, radius_m = :radius WHERE lower(name) = lower(:old)")
        .param("name", o.name()).param("lat", o.lat()).param("lng", o.lng()).param("radius", o.radiusM()).param("old", oldName).update();
  }

  private int count(String office) {
    return db.sql("SELECT count(*) FROM offices WHERE lower(name) = lower(:name)").param("name", office).query(Integer.class).single();
  }

  void deleteOffice(String name) {
    db.sql("DELETE FROM offices WHERE lower(name) = lower(:name)").param("name", name).update();
  }

  // ---------- log of changes ----------
  void log(LocalDateTime at, String who, String action, String detail) {
    db.sql("INSERT INTO audit_log (at, who, action, detail) VALUES (:at, :who, :action, :detail)")
        .param("at", at).param("who", who).param("action", action).param("detail", detail).update();
  }

  List<Change> lastChanges(int n) {
    return db.sql("SELECT at, who, action, detail FROM audit_log ORDER BY id DESC LIMIT :n").param("n", n).query(Change.class).list();
  }
}
