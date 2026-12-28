package com.boreymongkul.checkin;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One check-in or check-out: a row of the table "attendance". */
record Punch(
    long id, String staffId, String staffName, LocalDate workDate, Type type, LocalTime clockTime, String status,
    Double lat, Double lng, Integer distanceM, String editNote, boolean deleted) {

  enum Type {
    IN("Check-in"),
    OUT("Check-out");

    final String label;

    Type(String label) {
      this.label = label;
    }
  }

  private static final Pattern LATE = Pattern.compile("មកយឺត (\\d+)"), EARLY = Pattern.compile("ចេញមុន (\\d+)");

  String hm() {
    return Text.hm(clockTime);
  }

  int lateMinutes() {
    return minutes(LATE);
  }

  int earlyMinutes() {
    return minutes(EARLY);
  }

  private int minutes(Pattern p) {
    Matcher m = p.matcher(status);
    return m.find() ? Integer.parseInt(m.group(1)) : 0;
  }

  String mapUrl() {
    return lat == null || lng == null ? "" : "https://maps.google.com/?q=" + Text.number(lat) + "," + Text.number(lng);
  }
}
