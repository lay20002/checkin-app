package com.boreymongkul.checkin;

import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Company settings from application.yml. In Code.gs this was CONFIG. */
@ConfigurationProperties("checkin")
record CompanyRules(
    String company,
    String companyEn,
    ZoneId timezone,
    LocalTime workStart,
    LocalTime workEnd,
    int lateAfterMinutes,
    LocalTime halfAmStart,
    LocalTime halfPmEnd,
    double officeLat,
    double officeLng,
    double maxDistanceM,
    double annualLeaveDays,
    double sickLeaveDays,
    int offMaxPerDay,
    String adminFirstPassword,
    String adminResetPassword,
    Pay pay) {

  record Pay(
      double khrPerUsd,
      boolean deductAbsent,
      boolean deductLate,
      double hoursPerDay,
      boolean nssf,
      double nssfEmployeeRate,
      double nssfMinKhr,
      double nssfMaxKhr,
      boolean nssfTaxDeductible,
      boolean salaryTax,
      double dependentKhr) {}
}
