package dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.bad.lending.application.shared;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.bad.lending.domain.model.loan.LoanId;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.out.OutputPort;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** Hands over the files, read as they are: the translation is left to the caller. */
public interface LoanFiles extends OutputPort {
  List<Path> loanFiles() throws IOException;

  Optional<File> archived(LoanId loan);

  void write(LoanId loan, OutputStream into);

  int count();
}
