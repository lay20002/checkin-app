package com.boreymongkul.checkin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/** 600 salaries that calcPay_() in Code.gs worked out: as the app is today, and with the payroll switches on. */
class PayCalculatorTest {
  @ParameterizedTest
  @CsvFileSource(resources = "/payroll-from-code-gs.csv", numLinesToSkip = 1)
  void givesTheSameAsTheOldApp(String switches, double salary, int workDays, double absent, double lateMin, double allowance, double bonus, double th13,
      double nssf, double tax, double other, double dependents, double rate, double absentDed, double lateDed, double gross, double nssfOut,
      double nssfKhr, double taxBase, double taxKhr, double taxOut, double net, double netKhr) {
    var calculator = new PayCalculator(Rules.with(!switches.equals("none"), switches.equals("all")));
    var r = calculator.calculate(new PayCalculator.Input(salary, workDays, absent, lateMin, allowance, bonus, th13, nssf, tax, other, dependents, rate));
    assertEquals(absentDed, r.absentDed());
    assertEquals(lateDed, r.lateDed());
    assertEquals(gross, r.gross());
    assertEquals(nssfOut, r.nssf());
    assertEquals(nssfKhr, r.nssfKhr());
    assertEquals(taxBase, r.taxBase());
    assertEquals(taxKhr, r.taxKhr());
    assertEquals(taxOut, r.tax());
    assertEquals(net, r.net());
    assertEquals(netKhr, r.netKhr());
  }
}
