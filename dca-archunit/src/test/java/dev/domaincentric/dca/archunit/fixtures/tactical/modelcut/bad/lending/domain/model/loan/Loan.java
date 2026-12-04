package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.loan;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.bad.lending.domain.model.member.Renewal;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Loan extends BaseAggregateRoot<Loan, LoanId> {
  private final LoanId id;
  private final Renewal renewal = null;
  private final Penalty penalty = null;

  private Loan(LoanId id) {
    this.id = id;
  }

  @Override
  public LoanId id() {
    return id;
  }
}
