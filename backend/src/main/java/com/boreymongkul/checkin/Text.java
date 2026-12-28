package com.boreymongkul.checkin;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;

/** Small helpers for text, dates and numbers. */
final class Text {
  static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
  static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

  private static final String SPACE = "[\\s\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]";
  private static final Pattern ENDS = Pattern.compile("^" + SPACE + "+|" + SPACE + "+$");
  private static final Pattern HIDDEN = Pattern.compile("(?:" + SPACE + "|[\\u200B-\\u200D])+");

  private Text() {}

  /** Never null, and without spaces at the ends. */
  static String clean(String v) {
    return v == null ? "" : ENDS.matcher(v).replaceAll("");
  }

  /** For comparing: no spaces, no invisible letters, capital letters. In Code.gs: norm_(). */
  static String norm(String v) {
    return v == null ? "" : HIDDEN.matcher(v).replaceAll("").toUpperCase(Locale.ROOT);
  }

  static boolean same(String a, String b) {
    return norm(a).equals(norm(b));
  }

  /** "2" instead of "2.0". */
  static String number(double n) {
    return n == 0 ? "0" : BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();
  }

  static String number(Number n) {
    return n == null ? "" : number(n.doubleValue());
  }

  /** Reads typed money such as "$1,200.50". Anything else is 0. In Code.gs: num_(). */
  static double money(String v) {
    String t = v == null ? "" : v.replaceAll("[$,]|" + SPACE, "");
    if (!t.matches("[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?")) return 0;
    double n = Double.parseDouble(t);
    return Double.isFinite(n) ? n : 0;
  }

  /** A date written yyyy-MM-dd. Empty gives null. Anything else stops with this message. */
  static LocalDate date(String v, String message) {
    String t = clean(v);
    if (t.isEmpty()) return null;
    try {
      if (t.length() == 10) return LocalDate.parse(t);
    } catch (DateTimeException e) {
      // falls through to the message
    }
    throw new RuleException(message);
  }

  static LocalDate needDate(String v, String message) {
    LocalDate d = date(v, message);
    if (d == null) throw new RuleException(message);
    return d;
  }

  /** A time written HH:mm. Empty gives null. */
  static LocalTime time(String v, String message) {
    String t = clean(v);
    if (t.isEmpty()) return null;
    try {
      if (t.length() == 5) return LocalTime.parse(t);
    } catch (DateTimeException e) {
      // falls through to the message
    }
    throw new RuleException(message);
  }

  /** A month written yyyy-MM, or null when it is not one. */
  static YearMonth month(String v) {
    try {
      return v != null && v.matches("\\d{4}-\\d{2}") ? YearMonth.parse(v) : null;
    } catch (DateTimeException e) {
      return null;
    }
  }

  static String hm(LocalTime t) {
    return t == null ? "" : t.format(HM);
  }

  static String stamp(LocalDateTime t) {
    return t == null ? "" : t.format(STAMP);
  }

  static String text(Object v) {
    return v == null ? "" : v.toString();
  }

  static String withNote(String note) {
    return note.isEmpty() ? "" : " - " + note;
  }
}
