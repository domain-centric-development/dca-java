package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.lending.application.shared;

import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;

/** Only an adapter calls it: no use case selects it. */
public interface Clock extends OutputPort {
  long now();

  String zone();
}
