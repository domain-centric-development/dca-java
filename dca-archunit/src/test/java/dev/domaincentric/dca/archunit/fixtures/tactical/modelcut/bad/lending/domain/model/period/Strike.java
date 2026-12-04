package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.period;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.MemberId;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Entity;

public final class Strike implements Entity<Strike, MemberId> {
  private final MemberId id;

  Strike(MemberId id) {
    this.id = id;
  }

  @Override
  public MemberId id() {
    return id;
  }
}
