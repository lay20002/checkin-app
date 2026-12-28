package com.boreymongkul.checkin;

import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import org.springframework.stereotype.Component;

/** Five wrong PINs or passwords lock that account for 15 minutes. */
@Component
class TryLimiter {
  private static final int MAX_FAILS = 5;
  private static final Duration LOCK = Duration.ofMinutes(15);

  private static final class Fails {
    int count;
    Instant until = Instant.MAX;
  }

  private final Map<String, Fails> fails = new ConcurrentHashMap<>();

  /** Runs the check, one at a time for each account, so many fast tries together cannot pass the limit. */
  boolean check(String account, String lockedMessage, BooleanSupplier right) {
    if (fails.size() > 5000) fails.values().removeIf(f -> f.until.isBefore(Instant.now()));
    Fails f = fails.computeIfAbsent(account, k -> new Fails());
    synchronized (f) {
      if (f.until.isBefore(Instant.now())) f.count = 0;
      if (f.count >= MAX_FAILS) throw new RuleException(TOO_MANY_REQUESTS, lockedMessage);
      boolean ok = right.getAsBoolean();
      f.count = ok ? 0 : f.count + 1;
      f.until = Instant.now().plus(LOCK);
      return ok;
    }
  }
}
