package dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.domain.model.member;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Member extends BaseAggregateRoot<Member, MemberId> {
  private final MemberId id;

  private Member(MemberId id) {
    this.id = id;
  }

  static Member join(MemberId id) {
    return new Member(id);
  }

  @Override
  public MemberId id() {
    return id;
  }
}
