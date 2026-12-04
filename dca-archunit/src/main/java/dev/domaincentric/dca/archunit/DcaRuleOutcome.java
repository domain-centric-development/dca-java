package dev.domaincentric.dca.archunit;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What happened when a rule was evaluated under a {@link DcaRuleSelection}.
 *
 * <p>A skipped or warned rule is not a rule that vanished: it carries the reason it was lowered, so
 * the test report still shows that the rule exists and what the team decided about it.
 *
 * @param ruleId the rule's identifier
 * @param status how the evaluation ended
 * @param message the violation report for {@link Status#FAILED} and {@link Status#WARNED}, the
 *     recorded reason for {@link Status#SKIPPED}, {@code null} when the rule simply passed
 * @param violations the violations one by one, without the rule id prefix — what {@link
 *     Status#FAILED} and {@link Status#WARNED} found, or what an informational rule observed; empty
 *     otherwise
 */
public record DcaRuleOutcome(
    String ruleId, Status status, String message, List<String> violations) {

  public DcaRuleOutcome {
    Objects.requireNonNull(ruleId, "ruleId");
    Objects.requireNonNull(status, "status");
    violations = violations == null ? List.of() : List.copyOf(violations);
  }

  /** An outcome without single violations — a pass or a switched-off rule. */
  public DcaRuleOutcome(String ruleId, Status status, String message) {
    this(ruleId, status, message, List.of());
  }

  /** How the evaluation of a rule ended. */
  public enum Status {
    /** No violations — or none left after the tolerated ones were filtered out. */
    PASSED,
    /** Violations of a rule at {@link DcaSeverity#ERROR}. */
    FAILED,
    /** Violations of a rule at {@link DcaSeverity#WARN} — reported, but the build stays green. */
    WARNED,
    /** The rule was switched {@link DcaSeverity#OFF} and did not run. */
    SKIPPED
  }

  public Optional<String> messageText() {
    return Optional.ofNullable(message);
  }

  public boolean failed() {
    return status == Status.FAILED;
  }
}
