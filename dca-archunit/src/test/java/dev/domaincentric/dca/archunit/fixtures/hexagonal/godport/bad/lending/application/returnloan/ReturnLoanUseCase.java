package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.bad.lending.application.returnloan;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.bad.lending.application.shared.LoanStore;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.in.UseCase;
import java.util.Optional;

public class ReturnLoanUseCase implements UseCase<String, String> {
  private final LoanStore loans;

  public ReturnLoanUseCase(LoanStore loans) {
    this.loans = loans;
  }

  @Override
  public String execute(String loan) {
    return Optional.of(loan).map(l -> loans.find(l)).orElseThrow();
  }
}
