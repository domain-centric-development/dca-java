package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.period;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Value;

public record LendingPeriod(int days) implements Value {}
