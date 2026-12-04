package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.good.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record LoanOpened(UUID eventId, Instant occurredOn, LoanId loan) implements DomainEvent {}
