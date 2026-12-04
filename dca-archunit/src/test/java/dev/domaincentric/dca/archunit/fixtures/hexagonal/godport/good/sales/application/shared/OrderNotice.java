package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.application.shared;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model.Order;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;

/** A method naming no domain type is in no group: it neither links nor splits. */
public interface OrderNotice extends OutputPort {
  void send(Order order);

  long pending();
}
