package com.boreymongkul.checkin;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;

/** Reads staff, requests and holidays, and knows the time in Phnom Penh. */
@Component
class CompanyLoader {
  private final CompanyRules rules;
  private final Clock clock;
  private final StaffRepository staff;
  private final RequestRepository requests;
  private final SettingsRepository settings;

  CompanyLoader(CompanyRules rules, Clock clock, StaffRepository staff, RequestRepository requests, SettingsRepository settings) {
    this.rules = rules;
    this.clock = clock;
    this.staff = staff;
    this.requests = requests;
    this.settings = settings;
  }

  LocalDateTime now() {
    return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
  }

  LocalDate today() {
    return now().toLocalDate();
  }

  Company load() {
    return new Company(rules, today(), staff.all(), requests.all(), settings.holidays());
  }
}
