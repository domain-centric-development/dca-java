package dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Loan extends BaseAggregateRoot<Loan, LoanId> {
  private final LoanId id;

  private Loan(LoanId id) {
    this.id = id;
  }

  public static Loan open(LoanId id) {
    return new Loan(id);
  }

  @Override
  public LoanId id() {
    return id;
  }
}
