package dev.domaincentric.dca.archunit.fixtures.outside.good.ledger.domain;

import java.io.Serializable;
import java.io.StringReader;
import java.time.Instant;
import java.time.LocalDate;

/** Takes the instant as a value; an in-memory reader over a string reaches nothing outside. */
public record Posting(String account, int amount, Instant at) implements Serializable {
  public LocalDate day() {
    return LocalDate.ofInstant(at, java.time.ZoneOffset.UTC);
  }

  public StringReader memo() {
    return new StringReader(account);
  }
}
