package dev.domaincentric.dca.archunit.fixtures.tactical.rootports.good.lending.application.shared;

import dev.domaincentric.dca.archunit.fixtures.tactical.rootports.good.lending.domain.model.loan.LoanId;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;

/** A gateway that takes the root's id only. */
public interface ReminderGateway extends OutputPort {
  void remind(LoanId loan);
}
