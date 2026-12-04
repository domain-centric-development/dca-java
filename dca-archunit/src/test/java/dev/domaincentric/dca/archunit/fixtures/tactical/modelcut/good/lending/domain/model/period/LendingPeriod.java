package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.good.lending.domain.model.period;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Value;

public record LendingPeriod(int days) implements Value {}
