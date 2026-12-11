package dev.domaincentric.dca.archunit.fixtures.hexagonal.medium.bad.lending.application.shared;

import java.io.BufferedReader;
import java.io.UncheckedIOException;

/** A reader handed through an inherited method, and an unchecked I/O failure declared. */
public interface MemberText extends Source<BufferedReader> {
  void flush() throws UncheckedIOException;
}
