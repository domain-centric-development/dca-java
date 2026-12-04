package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.bad.lending.application.remindmember;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.bad.lending.application.shared.LoanStore;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.in.UseCase;

public class RemindMemberUseCase implements UseCase<String, String> {
  private final LoanStore loans;

  public RemindMemberUseCase(LoanStore loans) {
    this.loans = loans;
  }

  @Override
  public String execute(String member) {
    loans.notifyMember(member, "due");
    return member;
  }
}
