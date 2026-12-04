package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.member;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.MemberId;
import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.loan.LoanId;
import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.loan.Penalty;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Member extends BaseAggregateRoot<Member, MemberId> {
  private final MemberId id;
  private final LoanId lastLoan = null;
  private final Penalty penalty = null;

  private Member(MemberId id) {
    this.id = id;
  }

  @Override
  public MemberId id() {
    return id;
  }
}
