package dev.domaincentric.dca.archunit.fixtures.outside.bad.ledger.domain;

/** Asks the environment, a system property and the system clock. */
public class Ledger {
  public String region() {
    return System.getenv("LEDGER_REGION") + System.getProperty("ledger.mode");
  }

  public long stamp() {
    return System.currentTimeMillis() + System.nanoTime();
  }
}
