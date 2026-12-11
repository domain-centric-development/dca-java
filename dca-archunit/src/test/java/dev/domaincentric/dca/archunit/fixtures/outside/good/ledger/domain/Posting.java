package dev.domaincentric.dca.archunit.fixtures.outside.good.ledger.domain;

import java.io.Serializable;
import java.io.StringReader;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Takes the instant and its source as values; an in-memory reader over a string reaches nothing
 * outside, and a URI is a value.
 */
public record Posting(String account, int amount, Instant at, URI source) implements Serializable {
  public LocalDate day() {
    return LocalDate.ofInstant(at, java.time.ZoneOffset.UTC);
  }

  public StringReader memo() {
    return new StringReader(account);
  }
}
