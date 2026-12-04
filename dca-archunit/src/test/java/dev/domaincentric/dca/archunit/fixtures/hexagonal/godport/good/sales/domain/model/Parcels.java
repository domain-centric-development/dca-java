package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model;

import java.util.List;

/** A first-class collection: the parcels of one hand-over. */
public record Parcels(List<Parcel> items) {}
