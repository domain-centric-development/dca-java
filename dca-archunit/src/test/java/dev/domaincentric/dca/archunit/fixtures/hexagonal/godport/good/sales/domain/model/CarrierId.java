package dev.domaincentric.dca.archunit.fixtures.hexagonal.godport.good.sales.domain.model;

import dev.domaincentric.dca.buildingblocks.ddd.tactical.Id;

/** The identity of one shipping carrier. */
public record CarrierId(String value) implements Id {}
