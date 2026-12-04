package dev.domaincentric.dca.archunit.fixtures.features.compat.sales.domain.model.order;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record OrderPlaced(UUID eventId, Instant occurredOn, OrderId orderId)
    implements DomainEvent {}
