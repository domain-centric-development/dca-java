package dev.domaincentric.dca.buildingblocks.ddd.tactical;

import java.util.List;
import java.util.Objects;

/**
 * Composite specification: satisfied when at least one operand is satisfied — with none, never.
 *
 * @param <T> the candidate type
 */
public record AnyOfSpecification<T>(List<Specification<T>> operands)
    implements CompositeSpecification<T> {

  /** Rejects a missing operand. */
  public AnyOfSpecification {
    operands = List.copyOf(Objects.requireNonNull(operands, "operands"));
  }

  @Override
  public boolean isSatisfiedBy(T candidate) {
    return operands.stream().anyMatch(operand -> operand.isSatisfiedBy(candidate));
  }
}
