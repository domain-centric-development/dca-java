package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.good.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Factory;

public final class LoanFactory implements Factory {
  public java.util.Optional<Loan> create(LoanId id) {
    return java.util.Optional.of(Loan.open(id));
  }
}
