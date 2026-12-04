package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.application.shared;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model.Price;
import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model.Sku;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;
import java.util.List;
import java.util.Map;

/** Overloads of one lookup name the same types and are linked. */
public interface PriceLookup extends OutputPort {
  Price priceOf(Sku sku);

  Map<Sku, Price> priceOf(List<Sku> skus);
}
