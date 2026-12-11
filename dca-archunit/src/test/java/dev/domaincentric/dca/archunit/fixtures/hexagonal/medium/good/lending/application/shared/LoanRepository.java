package dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.application.shared;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.domain.model.loan.Loan;
import dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.domain.model.loan.LoanId;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.Repository;
import java.util.List;

/** A repository that speaks the model: the adapter behind it reads the files. */
public interface LoanRepository extends Repository<Loan, LoanId> {
  List<Loan> all();
}
