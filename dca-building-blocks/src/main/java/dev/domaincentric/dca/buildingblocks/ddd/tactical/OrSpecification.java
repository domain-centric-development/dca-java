package dev.domaincentric.dca.buildingblocks.ddd.tactical;

import java.util.Objects;

/**
 * Composite specification: satisfied when {@code left} or {@code right} is satisfied.
 *
 * @param <T> the candidate type
 */
public record OrSpecification<T>(Specification<T> left, Specification<T> right)
    implements CompositeSpecification<T> {

  /** Rejects a missing operand. */
  public OrSpecification {
    Objects.requireNonNull(left, "left");
    Objects.requireNonNull(right, "right");
  }

  @Override
  public boolean isSatisfiedBy(T candidate) {
    return left.isSatisfiedBy(candidate) || right.isSatisfiedBy(candidate);
  }
}
