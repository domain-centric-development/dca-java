package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.returnloan;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.shared.LoanStore;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.in.UseCase;

public class ReturnLoanUseCase implements UseCase<String, String> {
  private final LoanStore loans;

  public ReturnLoanUseCase(LoanStore loans) {
    this.loans = loans;
  }

  @Override
  public String execute(String loan) {
    return loans.find(loan);
  }
}
