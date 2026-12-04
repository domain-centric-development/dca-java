package dev.domaincentric.dca.buildingblocks.ddd.tactical;

/**
 * The closed set of generic combinators over {@link Specification}: {@link AndSpecification},
 * {@link OrSpecification}, {@link NotSpecification}, {@link AllOfSpecification} and {@link
 * AnyOfSpecification}. Each holds its operands as data, so an outgoing adapter can walk the tree
 * and translate it into a query; every other specification is a leaf the adapter maps by type.
 *
 * @param <T> the candidate type
 */
public sealed interface CompositeSpecification<T> extends Specification<T>
    permits AndSpecification,
        OrSpecification,
        NotSpecification,
        AllOfSpecification,
        AnyOfSpecification {}
