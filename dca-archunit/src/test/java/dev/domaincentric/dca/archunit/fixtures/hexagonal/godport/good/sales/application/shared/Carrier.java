package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.application.shared;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model.CarrierId;
import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model.Parcel;
import dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model.Parcels;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;

/**
 * One carrier among several: its own identity neither links nor splits, and the collection of
 * parcels links with the parcel.
 */
public interface Carrier extends OutputPort {
  CarrierId carrierId();

  void hand(Parcel parcel);

  Parcels handedToday();
}
