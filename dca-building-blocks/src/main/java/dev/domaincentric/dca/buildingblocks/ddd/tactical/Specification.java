package dev.domaincentric.dca.buildingblocks.ddd.tactical;

import java.util.List;

/**
 * Marker interface for Specifications.
 *
 * <p>Specifications express business rules as first-class objects. They test whether an object
 * satisfies certain criteria and can be combined to create complex business rules.
 *
 * <p><b>Use Cases:</b>
 *
 * <ul>
 *   <li>Validating whether an object meets certain criteria
 *   <li>Selecting objects from a collection
 *   <li>Specifying how to create objects that fulfill requirements
 * </ul>
 *
 * <p><b>Characteristics:</b>
 *
 * <ul>
 *   <li>Immutable value objects
 *   <li>Combinable (AND, OR, NOT operations)
 *   <li>Express business rules in the Ubiquitous Language
 *   <li>Carries no container stereotype - a specification is a value object
 *   <li>Part of the domain model
 * </ul>
 *
 * <p><b>Example:</b>
 *
 * <pre>{@code
 * public final class ProductAvailabilitySpecification implements Specification<Product> {
 *   @Override
 *   public boolean isSatisfiedBy(Product product) {
 *     return product.isAvailable();
 *   }
 * }
 *
 * Specification<Product> sellable =
 *     new ProductAvailabilitySpecification().and(new PricedSpecification().not());
 * }</pre>
 *
 * <p><b>Combinators:</b> {@link #and(Specification)}, {@link #or(Specification)}, {@link #not()},
 * {@link #allOf(List)} and {@link #anyOf(List)} build the {@link CompositeSpecification} types
 * {@link AndSpecification}, {@link OrSpecification}, {@link NotSpecification}, {@link
 * AllOfSpecification} and {@link AnyOfSpecification}. They are generic, carry no domain meaning and
 * are inspectable data, so a domain model never declares its own.
 *
 * <p><b>Translation:</b> a specification exists so an outgoing adapter can translate it into a
 * query. The adapter walks the tree — the composites generically, each leaf type by a mapping it
 * owns — and refuses a leaf it cannot translate. A leaf is therefore a domain type whose state is
 * values (value objects, ids), never a lambda: a lambda cannot reach the database. The building
 * blocks offer no lambda-based factory.
 *
 * <p><b>Pattern:</b> the interface is generic in the candidate type; {@link #isSatisfiedBy(Object)}
 * evaluates the specification for one candidate.
 *
 * <p><b>References:</b>
 *
 * <ul>
 *   <li>Eric Evans' Domain-Driven Design (2003), Chapter 9: "Specification"
 *   <li>Martin Fowler's <a href="https://martinfowler.com/apsupp/spec.pdf">Specifications
 *       Pattern</a>
 * </ul>
 *
 * @see <a href="https://www.domainlanguage.com/ddd/">Domain-Driven Design Reference</a>
 */
public interface Specification<T> {
  /** Whether the candidate satisfies this specification. */
  boolean isSatisfiedBy(T candidate);

  /** A specification satisfied when this one and {@code other} are both satisfied. */
  default Specification<T> and(Specification<T> other) {
    return new AndSpecification<>(this, other);
  }

  /** A specification satisfied when this one or {@code other} is satisfied. */
  default Specification<T> or(Specification<T> other) {
    return new OrSpecification<>(this, other);
  }

  /** A specification satisfied when this one is not. */
  default Specification<T> not() {
    return new NotSpecification<>(this);
  }

  /** A specification satisfied when every operand is satisfied; with none, always satisfied. */
  static <T> Specification<T> allOf(List<? extends Specification<T>> operands) {
    return new AllOfSpecification<>(List.copyOf(operands));
  }

  /** A specification satisfied when at least one operand is satisfied; with none, never. */
  static <T> Specification<T> anyOf(List<? extends Specification<T>> operands) {
    return new AnyOfSpecification<>(List.copyOf(operands));
  }
}
