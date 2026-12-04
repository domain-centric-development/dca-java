package dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.domain.model.member;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Id;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Value;

public record MemberId(String value) implements Id, Value {}
