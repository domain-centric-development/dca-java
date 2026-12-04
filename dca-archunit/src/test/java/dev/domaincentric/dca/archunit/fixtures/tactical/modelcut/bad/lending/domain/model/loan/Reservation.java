package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Reservation extends BaseAggregateRoot<Reservation, ReservationId> {
  private final ReservationId id;

  private Reservation(ReservationId id) {
    this.id = id;
  }

  @Override
  public ReservationId id() {
    return id;
  }
}
