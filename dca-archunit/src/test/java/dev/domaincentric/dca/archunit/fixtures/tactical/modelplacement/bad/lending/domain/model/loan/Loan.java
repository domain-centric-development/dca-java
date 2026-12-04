package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model.loan;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.event.LoanOpened;
import dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model.Noted;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.BaseAggregateRoot;

public final class Loan extends BaseAggregateRoot<Loan, LoanId> {
  private final LoanId id;

  private Loan(LoanId id) {
    this.id = id;
  }

  public static Loan open(LoanId id) {
    return new Loan(id);
  }

  public LoanOpened opened() {
    return new LoanOpened(java.util.UUID.randomUUID(), java.time.Instant.EPOCH);
  }

  public Noted note() {
    return new Noted(java.util.UUID.randomUUID(), java.time.Instant.EPOCH);
  }

  @Override
  public LoanId id() {
    return id;
  }
}
