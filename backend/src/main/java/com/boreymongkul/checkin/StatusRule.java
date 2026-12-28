package com.boreymongkul.checkin;

import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;

/** Decides on time, late, left early or holiday. In Code.gs this was the middle of record_(). */
@Component
class StatusRule {
  static final String ON_TIME = "ទាន់ម៉ោង";

  private final CompanyRules rules;

  StatusRule(CompanyRules rules) {
    this.rules = rules;
  }

  /**
   * @param holiday name of the holiday, or null
   * @param half "AM" or "PM" when the person has approved half-day leave that day, or empty
   */
  String decide(Punch.Type type, LocalTime time, String holiday, String half) {
    if (holiday != null) return "ថ្ងៃបុណ្យ (" + holiday + ")";
    if (type == Punch.Type.IN) {
      long late = minutes("AM".equals(half) ? rules.halfAmStart() : rules.workStart(), time);
      return late > rules.lateAfterMinutes() ? "មកយឺត " + late + " នាទី" : ON_TIME;
    }
    long early = minutes(time, "PM".equals(half) ? rules.halfPmEnd() : rules.workEnd());
    return early > 0 ? "ចេញមុន " + early + " នាទី" : "ធម្មតា";
  }

  /** Minutes late, counted again when half-day leave was approved after the check-in. */
  int late(Punch in, String half) {
    if (!"AM".equals(half)) return in.lateMinutes();
    long late = minutes(rules.halfAmStart(), in.clockTime());
    return late > rules.lateAfterMinutes() ? (int) late : 0;
  }

  int early(Punch out, String half) {
    if (!"PM".equals(half)) return out.earlyMinutes();
    return (int) Math.max(0, minutes(out.clockTime(), rules.halfPmEnd()));
  }

  private static long minutes(LocalTime from, LocalTime to) {
    return ChronoUnit.MINUTES.between(from.truncatedTo(ChronoUnit.MINUTES), to.truncatedTo(ChronoUnit.MINUTES));
  }
}
