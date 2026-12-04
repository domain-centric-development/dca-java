package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Entity;

public final class Penalty implements Entity<Penalty, PenaltyId> {
  private final PenaltyId id;

  Penalty(PenaltyId id) {
    this.id = id;
  }

  @Override
  public PenaltyId id() {
    return id;
  }
}
