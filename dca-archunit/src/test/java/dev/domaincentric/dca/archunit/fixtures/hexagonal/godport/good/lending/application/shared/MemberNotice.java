package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.shared;

import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;

/** Called by one use case only, its methods form one group. */
public interface MemberNotice extends OutputPort {
  void send(String member, String text);

  void withdraw(String member);
}
