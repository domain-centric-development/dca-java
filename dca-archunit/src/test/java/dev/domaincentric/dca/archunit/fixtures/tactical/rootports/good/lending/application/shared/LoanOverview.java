package dev.domaincentric.dca.archunit.fixtures.tactical.rootports.good.lending.application.shared;

import java.util.List;

/** A read model: no aggregate root. */
public record LoanOverview(List<String> loans) {}
