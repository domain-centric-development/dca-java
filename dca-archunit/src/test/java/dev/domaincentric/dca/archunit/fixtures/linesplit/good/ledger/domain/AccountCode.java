package dev.domaincentric.dca.archunit.fixtures.linesplit.good.ledger.domain;

/** A value object parsing its own short notation splits nothing into lines. */
public record AccountCode(String prefix, int number) {
  public static AccountCode parse(String code) {
    String[] parts = code.split("-");
    return new AccountCode(parts[0], Integer.parseInt(parts[1]));
  }
}
