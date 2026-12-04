package dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.good.lending.domain.service;

import dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.good.lending.domain.model.loan.Loan;
import dev.domaincentric.dca.archunit.fixtures.tactical.modelplacement.good.lending.domain.model.member.Member;

/** Over two aggregates: a domain-service rule, not checked by DCA-TAC-033. */
public final class LendingAllowedSpecification {
  public boolean isSatisfiedBy(Member member, Loan loan) {
    return member != null && loan != null;
  }
}
