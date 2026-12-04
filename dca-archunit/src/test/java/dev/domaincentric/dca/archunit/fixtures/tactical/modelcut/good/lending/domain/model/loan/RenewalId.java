package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.good.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Id;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Value;

public record RenewalId(String value) implements Id, Value {}
