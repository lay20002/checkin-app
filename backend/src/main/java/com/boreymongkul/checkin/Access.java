package com.boreymongkul.checkin;

import java.util.regex.Pattern;

/** What a staff member may approve. The code is what the page sends and shows. */
enum Access {
  STAFF(""),
  MANAGER("Y"),
  HR("HR"),
  ADMIN("ADMIN");

  private static final Pattern YES = Pattern.compile("^(y|yes|1|true|✓|✔|☑|manager|បាទ|ចាស)$", Pattern.CASE_INSENSITIVE);

  final String code;

  Access(String code) {
    this.code = code;
  }

  static Access of(String typed) {
    String t = Text.clean(typed);
    if (t.equalsIgnoreCase("admin")) return ADMIN;
    if (t.equalsIgnoreCase("hr")) return HR;
    return YES.matcher(t).matches() ? MANAGER : STAFF;
  }
}
