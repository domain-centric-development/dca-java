package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model.member;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model.Noted;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Member extends BaseAggregateRoot<Member, MemberId> {
  private final MemberId id;

  private Member(MemberId id) {
    this.id = id;
  }

  public Noted note() {
    return new Noted(java.util.UUID.randomUUID(), java.time.Instant.EPOCH);
  }

  @Override
  public MemberId id() {
    return id;
  }
}
