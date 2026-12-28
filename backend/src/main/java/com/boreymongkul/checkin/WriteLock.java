package com.boreymongkul.checkin;

import java.util.function.Supplier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * One change at a time, all saved or nothing saved. In Code.gs: withLock_().
 * It stops, for example, two people from taking the last day-off place at the same moment.
 */
@Component
class WriteLock {
  private final TransactionTemplate transaction;
  private final JdbcClient db;

  WriteLock(PlatformTransactionManager manager, JdbcClient db) {
    this.transaction = new TransactionTemplate(manager);
    this.db = db;
  }

  <T> T run(Supplier<T> work) {
    return transaction.execute(status -> {
      db.sql("SELECT pg_advisory_xact_lock(20261228)").query((rs, i) -> 1).single();
      return work.get();
    });
  }
}
