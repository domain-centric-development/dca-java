package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.openloan;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.shared.LoanStore;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.in.UseCase;

public class OpenLoanUseCase implements UseCase<String, String> {
  private final LoanStore loans;

  public OpenLoanUseCase(LoanStore loans) {
    this.loans = loans;
  }

  @Override
  public String execute(String loan) {
    loans.save(loan);
    return loans.find(loan);
  }
}
