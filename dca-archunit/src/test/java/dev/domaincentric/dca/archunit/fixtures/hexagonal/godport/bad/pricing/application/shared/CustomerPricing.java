package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.bad.pricing.application.shared;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.bad.pricing.domain.model.Customer;
import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.bad.pricing.domain.model.CustomerId;
import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.bad.pricing.domain.model.Price;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;
import java.util.Optional;

/** Two concepts in one port: the customers and the prices share no domain type. */
public interface CustomerPricing extends OutputPort {
  Optional<Customer> findCustomer(CustomerId id);

  void saveCustomer(Customer customer);

  Price priceOf(String sku);

  long count();
}
