package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.remindmember;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.shared.MemberNotice;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.in.UseCase;

public class RemindMemberUseCase implements UseCase<String, String> {
  private final MemberNotice notice;

  public RemindMemberUseCase(MemberNotice notice) {
    this.notice = notice;
  }

  @Override
  public String execute(String member) {
    notice.withdraw(member);
    notice.send(member, "due");
    return member;
  }
}
