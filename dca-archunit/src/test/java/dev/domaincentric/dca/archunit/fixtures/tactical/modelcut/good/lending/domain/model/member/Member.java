package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.good.lending.domain.model.member;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.good.lending.domain.model.MemberId;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Member extends BaseAggregateRoot<Member, MemberId> {
  private final MemberId id;

  private Member(MemberId id) {
    this.id = id;
  }

  @Override
  public MemberId id() {
    return id;
  }
}
