package dev.domaincentric.dca.archunit.fixtures.outside.bad.sharedkernel.domain;

import java.time.Instant;

/** Reads the system clock: the shared kernel's domain is selected too. */
public record Period(Instant start, Instant end) {
  public boolean isOver() {
    return Instant.now().isAfter(end);
  }
}
