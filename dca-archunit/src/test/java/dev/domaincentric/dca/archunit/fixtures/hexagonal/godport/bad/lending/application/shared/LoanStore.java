package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.bad.lending.application.shared;

import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;

/** Two ports in one: the loans' persistence and the member notice, no use case calls both. */
public interface LoanStore extends OutputPort {
  void save(String loan);

  String find(String loan);

  void notifyMember(String member, String text);

  void purge();
}
