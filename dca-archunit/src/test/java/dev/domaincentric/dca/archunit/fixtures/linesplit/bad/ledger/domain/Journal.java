package dev.domaincentric.dca.archunit.fixtures.linesplit.bad.ledger.domain;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.LineNumberReader;
import java.io.StringReader;
import java.util.List;
import java.util.Scanner;

/** Holds the document's text and reads it line by line. */
public class Journal {
  private final String text;

  public Journal(String text) {
    this.text = text;
  }

  public List<String> entries() {
    return text.lines().toList();
  }

  public String first() throws IOException {
    return new BufferedReader(new StringReader(text)).readLine();
  }

  public String numbered() throws IOException {
    return new LineNumberReader(new StringReader(text)).readLine();
  }

  public String header() {
    return new Scanner(text).nextLine();
  }
}
