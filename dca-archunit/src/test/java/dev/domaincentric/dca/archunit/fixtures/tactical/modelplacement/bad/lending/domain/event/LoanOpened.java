package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.event;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record LoanOpened(UUID eventId, Instant occurredOn) implements DomainEvent {
  public static LoanOpened now() {
    return new LoanOpened(UUID.randomUUID(), Instant.EPOCH);
  }
}
