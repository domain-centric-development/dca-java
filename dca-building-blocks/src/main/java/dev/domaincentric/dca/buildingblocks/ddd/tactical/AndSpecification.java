package dev.domaincentric.dca.buildingblocks.ddd.tactical;

import java.util.Objects;

/**
 * Composite specification: satisfied when both {@code left} and {@code right} are satisfied.
 *
 * @param <T> the candidate type
 */
public record AndSpecification<T>(Specification<T> left, Specification<T> right)
    implements CompositeSpecification<T> {

  /** Rejects a missing operand. */
  public AndSpecification {
    Objects.requireNonNull(left, "left");
    Objects.requireNonNull(right, "right");
  }

  @Override
  public boolean isSatisfiedBy(T candidate) {
    return left.isSatisfiedBy(candidate) && right.isSatisfiedBy(candidate);
  }
}
