package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Fine extends BaseAggregateRoot<Fine, FineId> {
  private final FineId id;

  private Fine(FineId id) {
    this.id = id;
  }

  @Override
  public FineId id() {
    return id;
  }
}
