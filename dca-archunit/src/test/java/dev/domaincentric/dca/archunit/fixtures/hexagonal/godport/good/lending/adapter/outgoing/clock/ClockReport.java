package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.adapter.outgoing.clock;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.shared.Clock;

/** An adapter calls both methods of a port no use case calls. */
public class ClockReport {
  public String report(Clock clock) {
    return clock.zone() + clock.now();
  }
}
