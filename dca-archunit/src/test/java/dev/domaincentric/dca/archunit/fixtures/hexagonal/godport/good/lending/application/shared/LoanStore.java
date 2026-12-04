package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.shared;

import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;

/** One group: the use cases share find; purge is called by no use case and is in no group. */
public interface LoanStore extends OutputPort {
  void save(String loan);

  String find(String loan);

  void purge();
}
