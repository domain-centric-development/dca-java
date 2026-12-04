package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.good.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Entity;

public final class Renewal implements Entity<Renewal, RenewalId> {
  private final RenewalId id;

  Renewal(RenewalId id) {
    this.id = id;
  }

  @Override
  public RenewalId id() {
    return id;
  }
}
