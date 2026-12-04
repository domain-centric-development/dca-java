package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record Noted(UUID eventId, Instant occurredOn) implements DomainEvent {}
