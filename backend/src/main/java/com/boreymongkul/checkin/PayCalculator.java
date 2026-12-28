package com.boreymongkul.checkin;

import org.springframework.stereotype.Component;

/**
 * Works out one person's pay. In Code.gs: calcPay_() and salaryTax_().
 *
 * It uses double and rounds in the same places as the old app on purpose. PayCalculatorTest checks it against
 * numbers that calcPay_() itself produced, so please run that test after any change here.
 */
@Component
class PayCalculator {
  /** What goes in. absent is in days, the money is in USD. */
  record Input(double salary, int workDays, double absent, double lateMin, double allowance, double bonus, double th13,
      double nssf, double tax, double other, double dependents, double rate) {}

  record Result(double absentDed, double lateDed, double allowance, double bonus, double th13, double gross, double nssf, double nssfKhr,
      double taxBase, double taxKhr, double tax, double other, double net, double netKhr) {}

  /** Salary tax for residents, riel a month: up to this amount, this rate. */
  private static final double[][] TAX = {
      {1_500_000, 0}, {2_000_000, 0.05}, {8_500_000, 0.10}, {12_500_000, 0.15}, {Double.POSITIVE_INFINITY, 0.20}};

  private final CompanyRules.Pay rules;

  PayCalculator(CompanyRules rules) {
    this.rules = rules.pay();
  }

  Result calculate(Input p) {
    double rate = p.rate();
    double daily = p.salary() / Math.max(1, p.workDays());
    double absentDed = rules.deductAbsent() ? cents(daily * p.absent()) : 0;
    double lateDed = rules.deductLate() ? cents(daily / (rules.hoursPerDay() * 60) * p.lateMin()) : 0;
    double allowance = cents(p.allowance()), bonus = cents(p.bonus()), other = cents(p.other());
    double th13 = cents(Math.max(0, p.th13()));
    double gross = cents(Math.max(0, p.salary() - absentDed - lateDed + allowance + bonus + th13));
    double grossKhr = gross * rate;

    // NSSF and tax: when the switch is off, the number Admin typed is used
    double nssfKhr = rules.nssf() && gross > 0
        ? hundreds(Math.min(Math.max(grossKhr, rules.nssfMinKhr()), rules.nssfMaxKhr()) * rules.nssfEmployeeRate()) : 0;
    double taxBase = rules.salaryTax()
        ? Math.max(0, hundreds(grossKhr - (rules.nssfTaxDeductible() ? nssfKhr : 0) - p.dependents() * rules.dependentKhr())) : 0;
    double taxKhr = rules.salaryTax() ? salaryTax(taxBase) : 0;
    double nssf = rules.nssf() ? cents(nssfKhr / rate) : cents(Math.max(0, p.nssf()));
    double tax = rules.salaryTax() ? cents(taxKhr / rate) : cents(Math.max(0, p.tax()));

    double net = cents(gross - nssf - tax - other);
    return new Result(absentDed, lateDed, allowance, bonus, th13, gross, nssf, nssfKhr, taxBase, taxKhr, tax, other, net, hundreds(net * rate));
  }

  private static double salaryTax(double base) {
    double tax = 0, from = 0;
    for (double[] step : TAX) {
      if (base > from) tax += (Math.min(base, step[0]) - from) * step[1];
      from = step[0];
    }
    return hundreds(tax);
  }

  /** To the nearest cent. */
  static double cents(double n) {
    return Math.round(n * 100) / 100.0;
  }

  /** To the nearest 100 riel. */
  private static double hundreds(double n) {
    return Math.round(n / 100) * 100.0;
  }
}
