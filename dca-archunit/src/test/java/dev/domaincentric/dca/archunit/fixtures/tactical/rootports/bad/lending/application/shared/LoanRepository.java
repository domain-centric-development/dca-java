package dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.application.shared;

import dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.domain.model.loan.Loan;
import dev.domaincentric.dca.archunit.fixtures.tactical.rootports.bad.lending.domain.model.loan.LoanId;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.Repository;

public interface LoanRepository extends Repository<Loan, LoanId> {}
