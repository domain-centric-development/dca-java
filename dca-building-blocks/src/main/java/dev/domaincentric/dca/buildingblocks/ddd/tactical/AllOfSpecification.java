package dev.domaincentric.dca.buildingblocks.ddd.tactical;

import java.util.List;
import java.util.Objects;

/**
 * Composite specification: satisfied when every operand is satisfied — with none, always.
 *
 * @param <T> the candidate type
 */
public record AllOfSpecification<T>(List<Specification<T>> operands)
    implements CompositeSpecification<T> {

  /** Rejects a missing operand. */
  public AllOfSpecification {
    operands = List.copyOf(Objects.requireNonNull(operands, "operands"));
  }

  @Override
  public boolean isSatisfiedBy(T candidate) {
    return operands.stream().allMatch(operand -> operand.isSatisfiedBy(candidate));
  }
}
