package com.boreymongkul.checkin;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AdminUserRepository {
  private static final String SELECT = """
      SELECT username, name, password_hash, role, status, must_change, created_at, last_login, staff_id FROM admin_users""";

  private final JdbcClient db;

  AdminUserRepository(JdbcClient db) {
    this.db = db;
  }

  List<AdminUser> all() {
    return db.sql(SELECT + " ORDER BY username").query(AdminUser.class).list();
  }

  Optional<AdminUser> find(String username) {
    return db.sql(SELECT + " WHERE username = :u").param("u", username).query(AdminUser.class).optional();
  }

  void add(AdminUser a) {
    db.sql("""
            INSERT INTO admin_users (username, name, password_hash, role, status, must_change, created_at, last_login, staff_id)
            VALUES (:username, :name, :passwordHash, :role, :status, :mustChange, :createdAt, :lastLogin, :staffId)""").paramSource(a).update();
  }

  void update(AdminUser a) {
    db.sql("""
            UPDATE admin_users SET name = :name, password_hash = :passwordHash, role = :role, status = :status, must_change = :mustChange,
              last_login = :lastLogin, staff_id = :staffId WHERE username = :username""").paramSource(a).update();
  }

  void signedIn(String username, LocalDateTime now) {
    db.sql("UPDATE admin_users SET last_login = :now WHERE username = :u").param("now", now).param("u", username).update();
  }

  void rename(String from, String to) {
    db.sql("UPDATE admin_users SET username = :to WHERE username = :from").param("to", to).param("from", from).update();
  }

  void delete(String username) {
    db.sql("DELETE FROM admin_users WHERE username = :u").param("u", username).update();
  }
}
