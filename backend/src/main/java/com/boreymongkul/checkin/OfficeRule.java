package com.boreymongkul.checkin;

import java.util.Comparator;
import java.util.List;

/** Checks that the phone is close enough to the office. In Code.gs: checkOffice_() and distanceM_(). */
final class OfficeRule {
  record Office(String name, double lat, double lng, double radiusM) {}

  record Result(String office, long distanceM, boolean allowed) {}

  private OfficeRule() {}

  /** Staff with a project must be at that project. Staff without one may use any office. */
  static Result check(List<Office> offices, String branch, double lat, double lng) {
    List<Office> mine = offices.stream().filter(o -> o.name().equalsIgnoreCase(branch)).toList();
    return (mine.isEmpty() ? offices : mine).stream()
        .min(Comparator.comparingDouble(o -> distance(lat, lng, o) - o.radiusM()))
        .map(o -> new Result(o.name(), distance(lat, lng, o), distance(lat, lng, o) <= o.radiusM()))
        .orElseThrow();
  }

  private static long distance(double lat, double lng, Office o) {
    double dLat = Math.toRadians(o.lat() - lat);
    double dLng = Math.toRadians(o.lng() - lng);
    double a = Math.pow(Math.sin(dLat / 2), 2)
        + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(o.lat())) * Math.pow(Math.sin(dLng / 2), 2);
    return Math.round(2 * 6_371_000 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
  }
}
