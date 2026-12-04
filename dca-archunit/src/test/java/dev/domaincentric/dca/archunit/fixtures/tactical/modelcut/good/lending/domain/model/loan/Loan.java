package dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.good.lending.domain.model.loan;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.good.lending.domain.model.MemberId;
import dev.domaincentric.dca.archunit.fixtures.tactical.modelcut.good.lending.domain.model.period.LendingPeriod;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Loan extends BaseAggregateRoot<Loan, LoanId> {
  private final LoanId id;
  private final MemberId borrower = null;
  private final java.util.List<Renewal> renewals = java.util.List.of();
  private final LendingPeriod period = null;

  private Loan(LoanId id) {
    this.id = id;
  }

  @Override
  public LoanId id() {
    return id;
  }
}
