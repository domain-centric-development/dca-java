package dev.domaincentric.dca.archunit.fixtures.outside.good.sharedkernel.domain;

import java.time.Clock;
import java.time.Instant;

/** Reads the clock it is handed, never the system's. */
public record Period(Instant start, Instant end) {
  public boolean isOver(Clock clock) {
    return Instant.now(clock).isAfter(end);
  }
}
