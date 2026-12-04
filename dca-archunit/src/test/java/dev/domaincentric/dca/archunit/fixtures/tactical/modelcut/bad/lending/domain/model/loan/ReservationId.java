package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Id;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Value;

public record ReservationId(String value) implements Id, Value {}
