package dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.application.shared;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.domain.model.loan.LoanId;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;
import java.io.Closeable;
import java.util.List;

/** Closeable through the platform's own interface; its close() is not the port's signature. */
public interface LoanExport extends OutputPort, Closeable {
  void export(List<LoanId> loans);
}
