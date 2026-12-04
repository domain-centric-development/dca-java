package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.good.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Id;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Value;

public record LoanId(String value) implements Id, Value {}
