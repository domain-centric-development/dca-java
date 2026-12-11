package dev.domaincentric.dca.archunit.rules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import dev.domaincentric.dca.archunit.DcaArchitecture;
import dev.domaincentric.dca.archunit.DcaLayout;
import dev.domaincentric.dca.archunit.DcaRule;
import dev.domaincentric.dca.archunit.Fixtures;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/** Self-test of {@link OnionRules} against the shared hexagonal fixture tree. */
class OnionRulesTest {

  private static final String FIXTURES = Fixtures.ROOT + ".hexagonal";
  private static final String ASYNCHRONY = Fixtures.ROOT + ".asynchrony";
  private static final String OUTSIDE = Fixtures.ROOT + ".outside";
  private static final String LINE_SPLIT = Fixtures.ROOT + ".linesplit";

  @TestFactory
  Stream<DynamicTest> goodFixturePasses() {
    return Fixtures.goodFixturePasses(
        OnionRules::new,
        FIXTURES + ".good",
        // experimental, stricter than the shared good fixture, whose aggregate reads the system
        // clock; positive fixture in fixtures.outside, see below
        "DCA-ONI-005");
  }

  /** Every onion rule has a negative fixture. */
  @TestFactory
  Stream<DynamicTest> badFixtureFails() {
    return Fixtures.badFixtureFails(
        OnionRules::new,
        FIXTURES + ".bad",
        // negative fixture in fixtures.asynchrony, see below
        "DCA-ONI-004",
        // negative fixture in fixtures.outside, see below
        "DCA-ONI-005",
        // negative fixture in fixtures.linesplit, see below
        "DCA-ONI-006");
  }

  @Test
  @DisplayName("DCA-ONI-004 passes a synchronous domain whose use case awaits")
  void aSynchronousDomainPasses() {
    Fixtures.passes(ASYNCHRONY + ".good", "DCA-ONI-004");
  }

  @Test
  @DisplayName(
      "DCA-ONI-004 reports a future and a nested publisher type in the domain, not the application"
          + " layer and not an awaitable of the code base's own")
  void asynchronousTypesInTheDomainAreReported() {
    String message = Fixtures.failure(ASYNCHRONY + ".bad", "DCA-ONI-004").getMessage();
    assertTrue(message.contains("domain.Ledger"), message);
    assertTrue(message.contains("domain.PostingFeed"), "nested type: " + message);
    assertFalse(message.contains("RecordPostingUseCase"), "application layer: " + message);
    assertFalse(message.contains("domain.Posting."), "own awaitable: " + message);
  }

  @Test
  @DisplayName("DCA-ONI-004 follows the configured asynchronous types")
  void theAsynchronousTypesAreConfigurable() {
    String pkg = ASYNCHRONY + ".bad";
    DcaLayout own =
        DcaLayout.forBasePackage(pkg).withAsynchronousTypes(pkg + ".ledger.domain.Deferred");
    String message = assertThrows(AssertionError.class, () -> check(own, pkg)).getMessage();
    assertTrue(message.contains("domain.Posting."), message);
    assertFalse(message.contains("domain.Ledger."), "the default list is replaced: " + message);

    check(DcaLayout.forBasePackage(pkg).withAsynchronousTypes(), pkg);
  }

  private static void check(DcaLayout layout, String pkg) {
    DcaRule rule =
        new OnionRules(layout)
            .rules().stream().filter(r -> r.id().equals("DCA-ONI-004")).findFirst().orElseThrow();
    rule.check(DcaArchitecture.of(layout, new ClassFileImporter().importPackages(pkg)));
  }

  @Test
  @DisplayName(
      "DCA-ONI-005 passes a domain handed its instant and clock, a URI, an in-memory reader and a use"
          + " case that reads the system clock")
  void aDomainThatReachesNothingOutsidePasses() {
    Fixtures.passes(OUTSIDE + ".good", "DCA-ONI-005");
  }

  @Test
  @DisplayName(
      "DCA-ONI-005 reports files, the environment, the system clock, processes, the network and"
          + " the standard output in the domain, the shared kernel's included")
  void aDomainReachingOutsideIsReported() {
    String message = Fixtures.failure(OUTSIDE + ".bad", "DCA-ONI-005").getMessage();
    assertTrue(message.contains("java.nio.file.Files"), message);
    assertTrue(message.contains("java.io.UncheckedIOException"), message);
    assertTrue(message.contains("System.getenv"), message);
    assertTrue(message.contains("System.getProperty"), message);
    assertTrue(message.contains("System.currentTimeMillis"), message);
    assertTrue(message.contains("System.nanoTime"), message);
    assertTrue(message.contains("java.lang.ProcessBuilder"), message);
    assertTrue(message.contains("Runtime.exec"), message);
    assertTrue(message.contains("java.io.PrintStream"), message);
    assertTrue(message.contains("java.net.InetAddress"), message);
    assertTrue(message.contains("java.net.URL"), message);
    assertFalse(message.contains("java.net.URI"), "a URI is a value: " + message);
    assertTrue(message.contains("sharedkernel.domain.Period"), "shared kernel: " + message);
    assertTrue(message.contains("Instant.now()"), message);
  }

  @Test
  @DisplayName(
      "DCA-ONI-006 passes a value object that splits its own notation and a use case that splits"
          + " lines")
  void aDomainThatSplitsNoLinesPasses() {
    Fixtures.passes(LINE_SPLIT + ".good", "DCA-ONI-006");
  }

  @Test
  @DisplayName("DCA-ONI-006 reports String.lines, readLine on a buffered reader and nextLine")
  void aDomainSplittingLinesIsReported() {
    String message = Fixtures.failure(LINE_SPLIT + ".bad", "DCA-ONI-006").getMessage();
    assertTrue(message.contains("String.lines()"), message);
    assertTrue(message.contains("BufferedReader.readLine()"), message);
    assertTrue(message.contains("LineNumberReader.readLine()"), "a subtype: " + message);
    assertTrue(message.contains("Scanner.nextLine()"), message);
  }
}
