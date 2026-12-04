package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.member.MemberStatus;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Value;

public record Shelf(MemberStatus status) implements Value {}
