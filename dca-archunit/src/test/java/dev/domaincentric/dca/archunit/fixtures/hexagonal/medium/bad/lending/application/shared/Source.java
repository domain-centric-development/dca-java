package dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.bad.lending.application.shared;

import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;

/** A generic source; the port below binds its type argument to a reader. */
public interface Source<T> extends OutputPort {
  T open();
}
