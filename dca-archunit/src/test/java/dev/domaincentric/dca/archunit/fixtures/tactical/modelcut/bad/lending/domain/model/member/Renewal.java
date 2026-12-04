package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.member;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.loan.RenewalId;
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
