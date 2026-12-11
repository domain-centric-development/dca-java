package dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.adapter.outgoing.files;

import dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.application.shared.LoanRepository;
import dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.domain.model.loan.Loan;
import dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.good.lending.domain.model.loan.LoanId;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** The adapter reads the medium and returns the model. */
public class LoanFiles implements LoanRepository {
  private final Path directory;

  public LoanFiles(Path directory) {
    this.directory = directory;
  }

  @Override
  public List<Loan> all() {
    try (var files = Files.list(directory)) {
      return files.map(f -> Loan.open(new LoanId(f.getFileName().toString()))).toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Override
  public Optional<Loan> findById(LoanId id) {
    return all().stream().filter(l -> l.id().equals(id)).findFirst();
  }

  @Override
  public Loan save(Loan loan) {
    return loan;
  }

  @Override
  public void deleteById(LoanId id) {}
}
