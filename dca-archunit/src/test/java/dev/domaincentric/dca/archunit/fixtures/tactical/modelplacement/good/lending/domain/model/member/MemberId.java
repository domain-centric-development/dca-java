package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.good.lending.domain.model.member;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Id;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Value;

public record MemberId(String value) implements Id, Value {}
