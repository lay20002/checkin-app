package com.boreymongkul.checkin;

import java.time.LocalTime;
import java.time.ZoneId;

/** The company rules as they are in application.yml, for the tests. */
final class Rules {
  private Rules() {}

  static CompanyRules with(boolean nssfAndTax, boolean deductions) {
    var pay = new CompanyRules.Pay(4000, deductions, deductions, 8, nssfAndTax, 0.02, 600_000, 1_500_000, deductions, nssfAndTax, 150_000);
    return new CompanyRules("", "", ZoneId.of("Asia/Phnom_Penh"), LocalTime.of(8, 30), LocalTime.of(17, 0), 15, LocalTime.of(13, 0), LocalTime.of(12, 0),
        11.532968, 104.993419, 200, 18, 7, 2, "", "", pay);
  }
}
