package dev.domaincentric.dca.archunit;

import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.EvaluationResult;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import com.tngtech.archunit.library.freeze.TextFileBasedViolationStore;
import com.tngtech.archunit.library.freeze.ViolationStore;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * Runs a single {@link DcaRule} the way a {@link DcaRuleSelection} asks for it: at its configured
 * severity, against a frozen baseline where one was requested, with the tolerated violations
 * filtered out.
 *
 * <p>Nothing here throws on a violation — the caller decides what a {@link DcaRuleOutcome} means.
 * {@link dev.domaincentric.dca.archunit.junit.DcaArchitectureTest} turns it into a failed, aborted
 * or passing test; {@link DcaRules#checkAll(DcaArchitecture)} into an {@link AssertionError}.
 */
public final class DcaRuleExecution {

  /**
   * The note a passing rule carries when its selection was empty: no class of the scan matched what
   * the rule selects, so it held for nothing. Only rules built on a single ArchUnit rule can say
   * so.
   */
  public static final String SELECTED_NOTHING =
      "selected nothing - no class of the scan matched, so the rule held for nothing; if the project"
          + " has such classes, the layout or a framework role misses them.";

  /** The phrase ArchUnit uses when a rule that forbids an empty selection checked no class. */
  private static final String ARCHUNIT_EMPTY_SELECTION = "failed to check any classes";

  private DcaRuleExecution() {}

  /** Evaluates one rule under the given selection. */
  public static DcaRuleOutcome execute(
      DcaRule rule, DcaArchitecture architecture, DcaRuleSelection selection) {
    DcaSeverity severity = selection.severityOf(rule.id());
    if (severity == DcaSeverity.OFF) {
      return new DcaRuleOutcome(
          rule.id(),
          DcaRuleOutcome.Status.SKIPPED,
          selection.reasonFor(rule.id()).orElse("switched off, no reason recorded"));
    }

    // A diagnostic asserts nothing: it observes and hands back what it saw, so it never fails and
    // its lines travel in the outcome instead of going to standard output, where no report and no
    // pipeline stage would see them.
    if (rule.kind() == DcaRule.Kind.INFORMATIONAL) {
      List<String> observed = rule.observe(architecture);
      return new DcaRuleOutcome(
          rule.id(),
          DcaRuleOutcome.Status.PASSED,
          observed.isEmpty() ? null : withRuleId(String.join("\n", observed), rule.id()),
          observed);
    }

    List<Pattern> ignored = compile(selection.ignoredViolationPatterns(rule.id()));
    List<String> lines = new ArrayList<>();
    Optional<String> violations = evaluate(rule, architecture, selection, ignored, lines);
    if (violations.isEmpty()) {
      return new DcaRuleOutcome(rule.id(), DcaRuleOutcome.Status.PASSED, null);
    }
    if (violations.get().startsWith(SELECTED_NOTHING)) {
      return new DcaRuleOutcome(
          rule.id(),
          DcaRuleOutcome.Status.PASSED,
          withRuleId(violations.get() + " Selects: " + rule.selects(), rule.id()));
    }
    String message =
        withRuleId(
            withReason(withRemedy(violations.get(), rule.remedy()), selection.reasonFor(rule.id())),
            rule.id());
    return severity == DcaSeverity.WARN
        ? new DcaRuleOutcome(rule.id(), DcaRuleOutcome.Status.WARNED, message, lines)
        : new DcaRuleOutcome(rule.id(), DcaRuleOutcome.Status.FAILED, message, lines);
  }

  /**
   * The violation report, or empty when the rule holds; the single violations are added to {@code
   * lines}.
   */
  private static Optional<String> evaluate(
      DcaRule rule,
      DcaArchitecture architecture,
      DcaRuleSelection selection,
      List<Pattern> ignored,
      List<String> lines) {
    Optional<ArchRule> archRule = rule.archRule(architecture);
    boolean frozen = selection.isFrozen(rule.id());

    if (archRule.isEmpty()) {
      if (frozen) {
        throw new IllegalArgumentException(
            "Rule "
                + rule.id()
                + " cannot be frozen: it runs several checks internally and has no single ArchUnit"
                + " rule to build a baseline from. Lower it to WARN instead.");
      }
      return runAndCatch(rule, architecture, ignored, lines);
    }

    // The rule is evaluated once, with an empty selection forbidden: a rule that selected nothing
    // passes, but says so, because a selection a layout or a framework role misses passes in
    // silence otherwise.
    ArchRule requiringClasses = archRule.get().allowEmptyShould(false);
    ArchRule effective =
        frozen
            ? FreezingArchRule.freeze(requiringClasses).persistIn(store(selection))
            : requiringClasses;
    EvaluationResult result;
    try {
      result = effective.evaluate(architecture.classes());
    } catch (AssertionError empty) {
      if (empty.getMessage() != null && empty.getMessage().contains(ARCHUNIT_EMPTY_SELECTION)) {
        return Optional.of(SELECTED_NOTHING);
      }
      throw empty;
    }
    if (!ignored.isEmpty()) {
      result = result.filterDescriptionsMatching(description -> !matchesAny(description, ignored));
    }
    if (!result.hasViolation()) {
      return Optional.empty();
    }
    lines.addAll(result.getFailureReport().getDetails());
    return Optional.of(result.getFailureReport().toString());
  }

  /** Fallback for rules that run their checks themselves. */
  private static Optional<String> runAndCatch(
      DcaRule rule, DcaArchitecture architecture, List<Pattern> ignored, List<String> found) {
    try {
      rule.check(architecture);
      return Optional.empty();
    } catch (DcaRuleViolation violation) {
      List<String> remaining =
          violation.violations().stream().filter(v -> !matchesAny(v, ignored)).toList();
      if (remaining.isEmpty() && !violation.violations().isEmpty()) {
        return Optional.empty();
      }
      found.addAll(remaining.isEmpty() ? List.of(violation.header()) : remaining);
      return Optional.of(
          ignored.isEmpty() ? violation.getMessage() : violation.retaining(remaining).getMessage());
    } catch (AssertionError violation) {
      // A rule that delegates to several ArchUnit rules: filter the report's lines instead.
      String message =
          violation.getMessage() == null ? violation.toString() : violation.getMessage();
      List<String> lines = new ArrayList<>(List.of(message.split("\n", -1)));
      String header = lines.isEmpty() ? "" : lines.remove(0);
      lines.removeIf(line -> line.isBlank() || matchesAny(line, ignored) || isReportFrame(line));
      if (lines.isEmpty()) {
        if (!ignored.isEmpty()) {
          return Optional.empty();
        }
        found.add(header);
        return Optional.of(message);
      }
      found.addAll(lines);
      if (ignored.isEmpty()) {
        return Optional.of(message);
      }
      lines.add(0, header);
      return Optional.of(String.join("\n", lines));
    }
  }

  /** A line of ArchUnit's report that frames the violations instead of being one. */
  private static boolean isReportFrame(String line) {
    String trimmed = line.trim();
    return trimmed.startsWith("Architecture Violation [")
        || trimmed.startsWith("Rule '")
        || trimmed.startsWith("Violations found:");
  }

  /**
   * A text-file store configured from the selection rather than from ArchUnit's global {@code
   * archunit.properties}: {@code FreezingArchRule} initialises its store itself, so the settings
   * have to be substituted at that moment.
   */
  private static ViolationStore store(DcaRuleSelection selection) {
    TextFileBasedViolationStore delegate = new TextFileBasedViolationStore();
    Properties configured = new Properties();
    selection
        .freezeStore()
        .map(Path::toString)
        .ifPresent(path -> configured.setProperty("default.path", path));
    configured.setProperty("default.allowStoreCreation", "true");
    configured.setProperty("default.allowStoreUpdate", "true");
    return new ViolationStore() {
      @Override
      public void initialize(Properties ignoredGlobalProperties) {
        delegate.initialize(configured);
      }

      @Override
      public boolean contains(ArchRule rule) {
        return delegate.contains(rule);
      }

      @Override
      public void save(ArchRule rule, List<String> violations) {
        delegate.save(rule, violations);
      }

      @Override
      public List<String> getViolations(ArchRule rule) {
        return delegate.getViolations(rule);
      }
    };
  }

  /**
   * Prefixes every line of a violation report with the rule id.
   *
   * <p>ArchUnit names the rule in its report header only, and a rule that collects its violations
   * itself names it nowhere. The id is what a reader switches off through {@link DcaRuleSelection},
   * what a review cites and what an agent matches a report line on — the rule title is not, because
   * it changes with a configured suffix. A line that already carries the id is left alone.
   */
  private static String withRuleId(String report, String id) {
    String prefix = "[" + id + "] ";
    List<String> prefixed = new ArrayList<>();
    for (String line : report.split("\n", -1)) {
      prefixed.add(line.isBlank() || line.contains(prefix) ? line : prefix + line);
    }
    return String.join("\n", prefixed);
  }

  /**
   * Appends the rule's remedy as a {@code Fix:} line, the way .NET's {@code
   * DcaRuleViolationException} formats its {@code fix} - one line about the rule, not one per
   * violation. It is added before the id is prefixed, so that line carries the id too.
   */
  private static String withRemedy(String violations, Optional<String> remedy) {
    return remedy.map(text -> violations + "\n\nFix: " + text).orElse(violations);
  }

  private static String withReason(String violations, Optional<String> reason) {
    return reason.map(text -> violations + "\n\nRecorded reason: " + text).orElse(violations);
  }

  private static boolean matchesAny(String text, List<Pattern> patterns) {
    return patterns.stream().anyMatch(pattern -> pattern.matcher(text).find());
  }

  private static List<Pattern> compile(List<String> regexes) {
    List<Pattern> patterns = new ArrayList<>(regexes.size());
    for (String regex : regexes) {
      patterns.add(Pattern.compile(regex, Pattern.DOTALL));
    }
    return patterns;
  }
}
