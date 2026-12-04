package dev.domaincentric.dca.buildingblocks.ddd.tactical;

import java.util.Objects;

/**
 * Composite specification: satisfied when {@code negated} is not satisfied.
 *
 * @param <T> the candidate type
 */
public record NotSpecification<T>(Specification<T> negated) implements CompositeSpecification<T> {

  /** Rejects a missing operand. */
  public NotSpecification {
    Objects.requireNonNull(negated, "negated");
  }

  @Override
  public boolean isSatisfiedBy(T candidate) {
    return !negated.isSatisfiedBy(candidate);
  }
}
