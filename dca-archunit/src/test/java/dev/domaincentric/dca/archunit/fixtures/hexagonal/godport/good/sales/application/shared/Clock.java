package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.application.shared;

import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;
import java.time.Instant;

/** One method, no domain type: nothing to split. */
public interface Clock extends OutputPort {
  Instant now();
}
