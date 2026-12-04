package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model.loan.Loan;
import dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model.loan.LoanId;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Factory;

public final class LoanFactory implements Factory {
  public Loan create(LoanId id) {
    return Loan.open(id);
  }
}
