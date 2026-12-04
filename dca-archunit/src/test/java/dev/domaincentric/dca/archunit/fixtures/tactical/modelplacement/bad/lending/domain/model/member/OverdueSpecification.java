package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model.member;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.bad.lending.domain.model.loan.Loan;
import dev.domaincentric.dca.buildingblocks.ddd.tactical.Specification;

public final class OverdueSpecification implements Specification<Loan> {
  @Override
  public boolean isSatisfiedBy(Loan candidate) {
    return false;
  }
}
