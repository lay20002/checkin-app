package com.boreymongkul.checkin;

import java.util.List;

/** Kinds of leave, in the order the page lists them. The code is what the monthly table shows. */
enum LeaveType {
  ANNUAL("ច្បាប់ឈប់សម្រាកប្រចាំឆ្នាំ", "AL"),
  HALF("ច្បាប់កន្លះថ្ងៃ", "H"), // old requests only; now half a day is AM or PM on any kind
  SICK("ច្បាប់ឈឺ", "SL"),
  MATERNITY("ច្បាប់លំហែមាតុភាព", "ML"),
  WEDDING("ច្បាប់រៀបអាពាហ៍ពិពាហ៍", "WL"),
  SPECIAL("ច្បាប់ឈប់សម្រាកពិសេស", "SP"),
  UNPAID("ច្បាប់គ្មានប្រាក់ឈ្នួល", "UL"),
  PERSONAL("ច្បាប់ផ្ទាល់ខ្លួន", "AL+"),
  OTHER("ផ្សេងៗ", "AL+");

  /** What staff can ask for today. The other kinds stay for old requests in the reports. */
  static final List<LeaveType> CAN_REQUEST = List.of(SICK, ANNUAL, UNPAID, WEDDING);

  final String label;
  final String code;

  LeaveType(String label, String code) {
    this.label = label;
    this.code = code;
  }

  /** Both take days from the same yearly balance. */
  boolean annual() {
    return this == ANNUAL || this == HALF;
  }

  boolean blockedOnProbation() {
    return annual() || this == SICK;
  }

  /** Days a year, or null when there is no limit. Annual leave has its own number for each person. */
  Double quota(CompanyRules rules) {
    return switch (this) {
      case SICK -> rules.sickLeaveDays();
      case MATERNITY -> 90.0;
      case WEDDING -> 7.0;
      default -> null;
    };
  }
}
