package dev.domaincentric.dca.archunit.fixtures.tactical.rootports.good.lending.application.shared;

import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.Store;
import java.util.Optional;

/** A read-model store. */
public interface LoanOverviewStore extends Store {
  Optional<LoanOverview> overview();
}
