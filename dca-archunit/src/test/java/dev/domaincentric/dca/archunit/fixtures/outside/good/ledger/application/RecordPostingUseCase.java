package dev.domaincentric.dca.archunit.fixtures.outside.good.ledger.application;

import dev.domaincentric.dca.archunit.fixtures.outside.good.ledger.domain.Posting;
import java.time.Instant;

/** Reads the clock outside the domain and hands the instant in. */
public class RecordPostingUseCase {
  public Posting execute(String account, int amount) {
    return new Posting(account, amount, Instant.now());
  }
}
