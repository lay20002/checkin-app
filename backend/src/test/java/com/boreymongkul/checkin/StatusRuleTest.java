package com.boreymongkul.checkin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StatusRuleTest {
  private final StatusRule rule = new StatusRule(Rules.with(false, false));

  @ParameterizedTest
  @CsvSource(nullValues = "-", value = {
      "IN,  08:30:00, -, '', ទាន់ម៉ោង",
      "IN,  08:45:59, -, '', ទាន់ម៉ោង",
      "IN,  08:46:00, -, '', មកយឺត 16 នាទី",
      "IN,  13:10:00, -, AM, ទាន់ម៉ោង",
      "IN,  13:20:00, -, AM, មកយឺត 20 នាទី",
      "OUT, 16:30:00, -, '', ចេញមុន 30 នាទី",
      "OUT, 17:00:00, -, '', ធម្មតា",
      "OUT, 12:00:00, -, PM, ធម្មតា",
      "IN,  11:00:00, Holiday, '', ថ្ងៃបុណ្យ (Holiday)",
  })
  void decides(Punch.Type type, LocalTime time, String holiday, String half, String expected) {
    assertEquals(expected, rule.decide(type, time, holiday, half));
  }
}
