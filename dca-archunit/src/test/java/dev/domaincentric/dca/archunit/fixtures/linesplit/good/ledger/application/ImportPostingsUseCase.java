package dev.domaincentric.dca.archunit.fixtures.linesplit.good.ledger.application;

import dev.domaincentric.dca.archunit.fixtures.linesplit.good.ledger.domain.AccountCode;
import java.util.List;

/** Outside the domain, splitting a document into lines is not selected. */
public class ImportPostingsUseCase {
  public List<AccountCode> execute(String document) {
    return document.lines().map(AccountCode::parse).toList();
  }
}
