package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.application.shared;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model.Order;
import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model.OrderId;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;
import java.util.List;
import java.util.Optional;

/** One aggregate's persistence: every method names the order. */
public interface OrderRepository extends OutputPort {
  void save(Order order);

  Optional<Order> findById(OrderId id);

  List<Order> findAll();

  List<Order> findByCustomer(String customer);
}
