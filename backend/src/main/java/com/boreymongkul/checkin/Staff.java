package com.boreymongkul.checkin;

import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Pattern;

/** One row of the table "staff", without the profile picture (it is big, and few screens need it). */
record Staff(
    String id, String name, String email, Double annualLeaveDays, String role, String phone, LocalDate probationEnd,
    LocalDate birthday, LocalDate joinDate, String branch, Double salary, Integer dependents, String pin,
    String gender, String marital, String dept, String idCard, String nssfNo, boolean active,
    UUID idPhoto, UUID nssfPhoto, Access access, Integer dayOff) {

  /** Sales, Engineering and QS work 7 days and choose one day off a week. */
  private static final Pattern FLEX = Pattern.compile("sale|engineer|\\bQS\\b|លក់|វិស្វក", Pattern.CASE_INSENSITIVE);

  boolean flex() {
    return FLEX.matcher(dept).find();
  }

  boolean onProbation(LocalDate today) {
    return probationEnd != null && !today.isAfter(probationEnd);
  }

  /** The department this person approves for, or empty. */
  String manages() {
    return access == Access.MANAGER ? dept : "";
  }
}
