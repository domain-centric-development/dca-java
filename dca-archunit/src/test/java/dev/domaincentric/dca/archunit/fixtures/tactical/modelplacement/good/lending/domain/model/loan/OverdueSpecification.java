package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.good.lending.domain.model.loan;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Specification;

public final class OverdueSpecification implements Specification<Loan> {
  @Override
  public boolean isSatisfiedBy(Loan candidate) {
    return false;
  }
}
