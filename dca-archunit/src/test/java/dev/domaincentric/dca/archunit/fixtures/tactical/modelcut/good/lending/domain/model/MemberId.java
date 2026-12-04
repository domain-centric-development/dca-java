package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.good.lending.domain.model;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Id;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Value;

public record MemberId(String value) implements Id, Value {}
