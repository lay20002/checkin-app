package com.boreymongkul.checkin;

import java.time.LocalDateTime;

/** An Admin account. role is "owner" or "admin"; status is "active", "pending" or "disabled". */
record AdminUser(String username, String name, String passwordHash, String role, String status, boolean mustChange,
    LocalDateTime createdAt, LocalDateTime lastLogin, String staffId) {

  boolean owner() {
    return role.equals("owner");
  }

  boolean active() {
    return status.equals("active");
  }

  /** How this person is written in the log of changes. */
  String signature() {
    return name + " (@" + username + ")";
  }
}
