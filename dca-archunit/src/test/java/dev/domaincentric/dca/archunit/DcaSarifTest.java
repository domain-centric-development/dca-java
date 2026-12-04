package dev.domaincentric.dca.archunit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DcaSarifTest {

  private static final String GOOD = "dev.domaincentric.dca.archunit.fixtures.naming.good";
  private static final String BAD = "dev.domaincentric.dca.archunit.fixtures.naming.bad";
  private static final String HEXAGONAL_BAD =
      "dev.domaincentric.dca.archunit.fixtures.hexagonal.bad";

  /** The module directory: the working directory of the test run, which holds src/test/java. */
  private static final Path MODULE = Path.of("").toAbsolutePath();

  private static String run(String pkg, DcaRuleSelection selection) {
    DcaArchitecture architecture =
        DcaArchitecture.of(
            DcaLayout.forBasePackage(pkg), new ClassFileImporter().importPackages(pkg));
    Map<String, DcaRuleOutcome> outcomes = new HashMap<>();
    for (DcaRule rule : DcaRules.selectFlat(architecture.layout(), selection)) {
      outcomes.put(rule.id(), DcaRuleExecution.execute(rule, architecture, selection));
    }
    return DcaSarif.render(architecture, selection, outcomes, MODULE);
  }

  private static List<String> results(String sarif) {
    String section = sarif.substring(sarif.indexOf("\"results\": ["));
    return section.lines().filter(line -> line.contains("\"ruleId\"")).toList();
  }

  private static String descriptor(String sarif, String id) {
    return sarif
        .lines()
        .filter(line -> line.contains("{\"id\": \"" + id + "\""))
        .findFirst()
        .orElseThrow(() -> new AssertionError(id + " not listed"));
  }

  @Test
  void theDocumentCarriesTheRequiredSarifFields() {
    String sarif = run(GOOD, DcaRuleSelection.all().onlyIds("DCA-NAM-001"));

    assertTrue(sarif.contains("\"version\": \"2.1.0\""), sarif);
    assertTrue(sarif.contains("\"$schema\": "), sarif);
    assertTrue(sarif.contains("\"name\": \"dca-archunit\""), sarif);
    assertTrue(sarif.contains("\"executionSuccessful\": true"), sarif);
    assertTrue(sarif.contains("\"PROJECTROOT\": {\"uri\": \"file:"), sarif);
    long listed = sarif.lines().filter(line -> line.contains("\"shortDescription\"")).count();
    assertEquals(DcaRules.all(DcaLayout.forBasePackage(GOOD)).size(), listed);
  }

  @Test
  void aViolationIsAResultWithItsIdAndARelativeFile() {
    String sarif = run(BAD, DcaRuleSelection.all().onlyIds("DCA-NAM-001"));

    List<String> results = results(sarif);
    assertFalse(results.isEmpty(), sarif);
    String result = results.get(0);
    assertTrue(result.contains("\"ruleId\": \"DCA-NAM-001\""), result);
    assertTrue(result.contains("\"level\": \"error\""), result);
    assertFalse(result.contains("[DCA-NAM-001]"), result);
    assertTrue(
        result.contains(
            "\"uri\": \"src/test/java/dev/domaincentric/dca/archunit/fixtures/naming/bad/"),
        result);
    assertTrue(result.contains("\"uriBaseId\": \"PROJECTROOT\""), result);
  }

  @Test
  void aViolationAtAnAccessCarriesItsLine() {
    String sarif = run(HEXAGONAL_BAD, DcaRuleSelection.all().onlySets("hexagonal", "layered"));

    Matcher line = Pattern.compile("\"startLine\": (\\d+)").matcher(sarif);
    assertTrue(line.find(), sarif);
    assertTrue(Integer.parseInt(line.group(1)) > 0, sarif);
  }

  @Test
  void disabledAndExperimentalRulesAreListedWithTheirState() {
    String sarif =
        run(GOOD, DcaRuleSelection.all().excluding("DCA-NAM-003", "the team decided so"));

    String disabled = descriptor(sarif, "DCA-NAM-003");
    assertTrue(disabled.contains("\"state\": \"disabled\""), disabled);
    assertTrue(disabled.contains("\"reason\": \"the team decided so\""), disabled);
    assertTrue(
        sarif.contains(
            "\"id\": \"DCA-NAM-003\", \"index\": "
                + index(sarif, "DCA-NAM-003")
                + "}, \"configuration\": {\"enabled\": false"),
        sarif);
    String experimental = descriptor(sarif, "DCA-TAC-035");
    assertTrue(experimental.contains("\"state\": \"experimental-off\""), experimental);
    assertTrue(experimental.contains("\"maturity\": \"experimental\""), experimental);
    assertTrue(experimental.contains("\"enabled\": false"), experimental);
    assertTrue(descriptor(sarif, "DCA-NAM-001").contains("\"state\": \"enabled\""));
  }

  @Test
  void aLoweredRuleReportsWarnings() {
    String sarif = run(BAD, DcaRuleSelection.all().onlyIds("DCA-NAM-001").warning("DCA-NAM-001"));

    assertTrue(results(sarif).stream().allMatch(r -> r.contains("\"level\": \"warning\"")), sarif);
  }

  @Test
  void aGreenRunHasNoResults() {
    String sarif = run(GOOD, DcaRuleSelection.all().onlyIds("DCA-NAM-001"));

    assertEquals(List.of(), results(sarif));
  }

  @Test
  void theFileGoesToTheConfiguredPathAndOffWritesNothing(@TempDir Path dir) throws Exception {
    Properties properties = new Properties();
    properties.setProperty("dca.sarif.path", "out/run.sarif");
    DcaSarif.Settings settings = DcaSarif.Settings.resolve(properties, Map.of(), dir);
    assertEquals(dir.resolve("out/run.sarif").toAbsolutePath().normalize(), settings.target());

    DcaArchitecture architecture =
        DcaArchitecture.of(
            DcaLayout.forBasePackage(GOOD), new ClassFileImporter().importPackages(GOOD));
    DcaSarif.write(settings, architecture, DcaRuleSelection.all(), Map.of());
    assertTrue(Files.readString(settings.target()).contains("\"results\": ["));

    DcaSarif.Settings off =
        DcaSarif.Settings.resolve(properties, Map.of("DCA_SARIF", "off"), dir.resolve("x"));
    assertFalse(off.enabled());
    assertEquals(
        dir.resolve("build/dca/rules.sarif").toAbsolutePath().normalize(),
        DcaSarif.Settings.resolve(new Properties(), Map.of(), dir).target());
    Files.writeString(dir.resolve("pom.xml"), "<project/>");
    assertEquals(
        dir.resolve("target/dca/rules.sarif").toAbsolutePath().normalize(),
        DcaSarif.Settings.resolve(new Properties(), Map.of(), dir).target());
  }

  @Test
  void aNestedCheckoutIsNotSearchedForSources(@TempDir Path dir) throws Exception {
    String fixture = "dev/domaincentric/dca/archunit/fixtures/naming/bad";
    Path source = MODULE.resolve("src/test/java/" + fixture);
    Files.createDirectories(dir.resolve(".work/tree"));
    Files.writeString(dir.resolve(".work/tree/.git"), "gitdir: elsewhere");
    for (String checkout : List.of("", ".work/tree/")) {
      Path target = dir.resolve(checkout + "src/main/java/" + fixture);
      try (var files = Files.walk(source)) {
        for (Path file : files.filter(Files::isRegularFile).toList()) {
          Path copy = target.resolve(source.relativize(file).toString());
          Files.createDirectories(copy.getParent());
          Files.copy(file, copy);
        }
      }
    }
    DcaRuleSelection selection = DcaRuleSelection.all().onlyIds("DCA-NAM-001");
    DcaArchitecture architecture =
        DcaArchitecture.of(
            DcaLayout.forBasePackage(BAD), new ClassFileImporter().importPackages(BAD));
    Map<String, DcaRuleOutcome> outcomes = new HashMap<>();
    for (DcaRule rule : DcaRules.selectFlat(architecture.layout(), selection)) {
      outcomes.put(rule.id(), DcaRuleExecution.execute(rule, architecture, selection));
    }
    String sarif = DcaSarif.render(architecture, selection, outcomes, dir);

    assertFalse(results(sarif).isEmpty(), sarif);
    assertTrue(
        results(sarif).stream().allMatch(r -> r.contains("\"uri\": \"src/main/java/")), sarif);
  }

  private static int index(String sarif, String id) {
    List<String> ids = sarif.lines().filter(line -> line.contains("\"shortDescription\"")).toList();
    for (int i = 0; i < ids.size(); i++) {
      if (ids.get(i).contains("{\"id\": \"" + id + "\"")) {
        return i;
      }
    }
    throw new AssertionError(id);
  }
}
