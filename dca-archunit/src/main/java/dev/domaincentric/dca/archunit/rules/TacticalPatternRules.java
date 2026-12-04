package dev.domaincentric.dca.archunit.rules;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.domain.JavaTypeVariable;
import dev.domaincentric.dca.archunit.DcaArchitecture;
import dev.domaincentric.dca.archunit.DcaLayout;
import dev.domaincentric.dca.archunit.DcaMarkers;
import dev.domaincentric.dca.archunit.DcaRule;
import dev.domaincentric.dca.archunit.DcaRuleSet;
import dev.domaincentric.dca.archunit.DcaRuleViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * DDD tactical patterns (building blocks): Aggregate Roots, Entities, Value Objects, Repositories,
 * Stores and enriched read models.
 *
 * <p>References: Evans, <i>Domain-Driven Design</i> (2003); Vernon, <i>Implementing DDD</i> (2013)
 * — especially the four Rules of Aggregate Design; Millett/Tune, <i>Patterns, Principles, and
 * Practices of DDD</i> (2015).
 */
public final class TacticalPatternRules implements DcaRuleSet {

  /**
   * Write vocabulary a Store must not declare, compared case-insensitively so that the same six
   * names are matched in both languages - {@code save} and {@code SaveAsync} are the same name.
   */
  private static final Set<String> REPOSITORY_METHOD_NAMES =
      Set.of("save", "deletebyid", "delete", "saveasync", "deletebyidasync", "deleteasync");

  private final DcaLayout layout;
  private final List<DcaRule> rules;

  public TacticalPatternRules(DcaLayout layout) {
    this.layout = Objects.requireNonNull(layout);
    this.rules =
        List.of(
            aggregateRootsImplementMarker(layout),
            aggregateRootsHoldNoOutputPorts(),
            aggregateRootsReferenceOtherAggregatesById(),
            entitiesHaveIdField(),
            entitiesHaveNoPublicConstructors(),
            domainModelHasNoPublicSetters(),
            entitiesReferenceAggregatesById(),
            valueObjectsContainNoEntities(),
            valueObjectClassesAreFinal(layout),
            valueObjectFieldsAreFinal(),
            valueObjectsHaveNoSetters(),
            valueObjectsAreRecordsOrHaveAttributeEquality(),
            repositoryInterfacesExtendMarker(layout),
            repositoryInterfacesResideInSharedOutputPorts(layout),
            repositoryImplementationsResideInOutgoingAdapters(layout),
            repositoriesOnlyForAggregateRoots(),
            repositoriesReturnNoNonRootEntities(),
            storeInterfacesExtendStoreMarker(),
            storeInterfacesResideInSharedOutputPorts(layout),
            storeImplementationsResideInOutgoingAdapters(layout),
            storeInterfacesHaveNoRepositorySemantics(),
            aggregateRootsHaveNoPublicConstructors(),
            valueObjectsHaveOneFactoryPerOrigin(),
            domainHoldsNoBarePrimitives(),
            ownedAggregatesAreLoadedThroughTheirOwner(),
            modelTypesReceiveADomainGatewayOnlyAsAParameter(),
            aggregateRootsLiveInAPackageOfTheirOwn(),
            entitiesLiveInThePackageOfTheirAggregate(),
            aggregatePackagesDoNotUseEachOther(),
            modelPackageDependsOnNoSubPackage(),
            domainEventsLiveWithTheAggregateThatRaisesThem(),
            specificationsLiveWithTheirAggregate(),
            factoriesLiveWithTheirAggregate(),
            aggregateRootsAreCarriedByTheirRepositoryOnly());
  }

  @Override
  public String name() {
    return "tactical";
  }

  @Override
  public List<DcaRule> rules() {
    return rules;
  }

  /** The layout this rule set was built for. */
  public DcaLayout layout() {
    return layout;
  }

  // ---------------------------------------------------------------------------------------------
  // Aggregate Root pattern
  // ---------------------------------------------------------------------------------------------

  public static DcaRule aggregateRootsImplementMarker(DcaLayout layout) {
    return DcaRule.of(
            "DCA-TAC-001",
            "Aggregate Roots must implement AggregateRoot<T, ID>",
            "Classes named *AggregateRoot must implement AggregateRoot interface (DDD pattern)",
            arch ->
                classes()
                    .that(arch.inDomainModel())
                    .and()
                    .haveSimpleNameEndingWith(layout.aggregateRootSuffix())
                    .and()
                    .areNotInterfaces()
                    .and()
                    .doNotHaveSimpleName(layout.aggregateRootSuffix())
                    .should(LayerConditions.be(arch.layout().markers().is("aggregateRoot")))
                    .allowEmptyShould(true))
        .selecting(
            "Non-interface classes in <module>.domain.model.. of every module root whose "
                + "simple name ends with AggregateRoot, the marker of the aggregate-root role "
                + "itself excluded.")
        .checking(
            "The class is assignable to the aggregate-root role - through the marker or an "
                + "intermediate base class. Only the name suffix triggers "
                + "selection - an aggregate root not named *AggregateRoot is never reported, and "
                + "an empty selection passes.");
  }

  public static DcaRule aggregateRootsHoldNoOutputPorts() {
    return DcaRule.check(
            "DCA-TAC-002",
            "Aggregate Roots must not hold references to Repositories or other Output Ports",
            "Aggregates are persistence-ignorant: use cases retrieve facts; external calculations belong"
                + " in domain services over supplied snapshots. Review callback parameters manually; this field check cannot prove semantic responsibility",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass aggregate :
                  concreteClassesAssignableTo(arch, arch.layout().markers().is("aggregateRoot"))) {
                for (JavaField field : aggregate.getAllFields()) {
                  JavaClass fieldType = field.getRawType();
                  if (arch.layout().markers().is("repository").test(fieldType)
                      || arch.layout().markers().is("outputPort").test(fieldType)) {
                    violations.add(
                        aggregate.getName()
                            + " has field '"
                            + field.getName()
                            + "' of type "
                            + fieldType.getName()
                            + " which is a repository/output port");
                  }
                }
              }
              fail(
                  "Aggregates must not have injected repositories or output ports; pass facts instead.",
                  violations);
            })
        .selecting(
            "Non-interface classes anywhere under scan assignable to AggregateRoot, "
                + "abstract ones included.")
        .checking(
            "No field of the class - inherited and static ones included, a static port breaks "
                + "persistence ignorance just the same - has a raw type assignable to Repository or to "
                + "any other OutputPort. Only the raw type is "
                + "inspected; a port hidden in a generic type argument is not seen. A port passed "
                + "as a method parameter is not a field and passes.");
  }

  public static DcaRule aggregateRootsReferenceOtherAggregatesById() {
    return DcaRule.check(
            "DCA-TAC-003",
            "Aggregate Roots must not have fields with other Aggregate Root types",
            "Vernon's Aggregate Design Rule #3: reference other Aggregates by identity to keep"
                + " aggregate boundaries and transactional consistency intact",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass aggregate :
                  concreteClassesAssignableTo(arch, arch.layout().markers().is("aggregateRoot"))) {
                for (JavaField field : TypeInspection.instanceFields(aggregate)) {
                  for (JavaClass involved : TypeInspection.involvedTypes(field, aggregate)) {
                    if (isConcreteAggregateRoot(involved, arch.layout().markers())) {
                      violations.add(
                          fieldDescription(aggregate, field, involved)
                              + " which is another aggregate root");
                    }
                  }
                }
              }
              fail(
                  "Aggregates must reference other aggregates by ID only (Vernon's Rule #3).",
                  violations);
            })
        .selecting(
            "Non-interface classes anywhere under scan assignable to AggregateRoot, "
                + "abstract ones included.")
        .checking(
            "No instance field - inherited ones included, static ones excluded - involves AggregateRoot through its type, arrays or nested generic arguments. Same-type references and interfaces extending the marker are included. Interfaces that do not extend the marker are invisible; references by id are valid.");
  }

  // ---------------------------------------------------------------------------------------------
  // Entity pattern
  // ---------------------------------------------------------------------------------------------

  public static DcaRule entitiesHaveIdField() {
    return DcaRule.check(
            "DCA-TAC-004",
            "Entities must have an ID field",
            "An Entity is defined by its identity, which is a value object implementing the Id marker",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass entity :
                  concreteClassesAssignableTo(arch, arch.layout().markers().is("entity"))) {
                if (entity.getModifiers().contains(JavaModifier.ABSTRACT)) {
                  continue;
                }
                boolean hasIdField =
                    entity.getAllFields().stream()
                        .anyMatch(f -> arch.layout().markers().is("id").test(f.getRawType()));
                if (!hasIdField) {
                  violations.add(
                      entity.getName()
                          + " has no field whose type implements "
                          + simpleName(arch.layout().markers().id()));
                }
              }
              fail(
                  "Entities must have an identity field typed as an Id value object (DDD pattern).",
                  violations);
            })
        .selecting(
            "Non-interface, non-abstract classes anywhere under scan assignable to Entity - "
                + "aggregate roots included, since AggregateRoot extends Entity.")
        .checking(
            "At least one field - inherited ones included - has a raw type assignable to "
                + "the Id marker. A String or UUID identity does not count, and the field's name "
                + "plays no role.");
  }

  public static DcaRule entitiesHaveNoPublicConstructors() {
    return DcaRule.check(
            "DCA-TAC-005",
            "Entities must not be instantiated directly from outside the aggregate",
            "Entities are created through their aggregate root so that the root can enforce its"
                + " invariants",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass entity : nonRootEntities(arch)) {
                String root = arch.moduleRootOf(entity.getPackageName());
                for (var constructor : entity.getConstructors()) {
                  for (var call : constructor.getCallsOfSelf()) {
                    JavaClass caller = call.getOriginOwner();
                    String domain =
                        root == null ? "" : root + "." + arch.layout().domainSubpackage();
                    boolean sameDomain =
                        root != null
                            && root.equals(arch.moduleRootOf(caller.getPackageName()))
                            && (caller.getPackageName().equals(domain)
                                || caller.getPackageName().startsWith(domain + "."));
                    boolean role =
                        arch.layout().markers().is("aggregateRoot").test(caller)
                            || arch.layout().markers().is("entity").test(caller)
                            || arch.layout().markers().is("factory").test(caller);
                    if (!caller.equals(entity) && !(sameDomain && role)) {
                      violations.add(
                          caller.getName()
                              + " constructs entity "
                              + entity.getName()
                              + " outside its domain construction boundary");
                    }
                  }
                }
              }
              fail(
                  "Entities are constructed by their own domain aggregate, entity or factory.",
                  violations);
            })
        .selecting("Constructor calls to non-root Entity types, records included.")
        .checking(
            "The caller is the entity itself or an AggregateRoot, Entity or Factory in the same context domain layer. Same aggregate ownership is not decidable: another aggregate in that context passes and needs review. Reconstitution goes through an aggregate or factory; reflection is not inspected.");
  }

  public static DcaRule domainModelHasNoPublicSetters() {
    return DcaRule.check(
            "DCA-TAC-006",
            "Domain model classes must not have public setter methods",
            "Behavior-rich domain models change state through intention-revealing methods from the"
                + " ubiquitous language, never through public setters",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass domainClass :
                  concreteClassesAssignableTo(arch, arch.layout().markers().is("entity"))) {
                for (JavaMethod method : domainClass.getAllMethods()) {
                  if (isSetter(method) && method.getModifiers().contains(JavaModifier.PUBLIC)) {
                    violations.add(
                        domainClass.getName() + " has public setter '" + method.getName() + "'");
                  }
                }
              }
              fail(
                  "Domain model classes must not expose public setters - use intention-revealing"
                      + " methods from the ubiquitous language.",
                  violations);
            })
        .selecting(
            "Non-interface classes anywhere under scan assignable to Entity - aggregate "
                + "roots included.")
        .checking(
            "No method - inherited ones included - is a public setter: a name starting with "
                + "set followed by an upper-case letter, exactly one parameter and return type "
                + "void. A non-public setter, a fluent setter returning the instance, or a "
                + "set-prefixed method with zero or two parameters does not count.");
  }

  public static DcaRule entitiesReferenceAggregatesById() {
    return DcaRule.check(
            "DCA-TAC-007",
            "Entities must not have fields with Aggregate Root types",
            "An entity inside an aggregate references other aggregates by identity only, otherwise the"
                + " aggregate boundary leaks",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass entity : nonRootEntities(arch)) {
                for (JavaField field : TypeInspection.instanceFields(entity)) {
                  for (JavaClass involved : TypeInspection.involvedTypes(field, entity)) {
                    if (isConcreteAggregateRoot(involved, arch.layout().markers())) {
                      violations.add(
                          fieldDescription(entity, field, involved)
                              + " which is an aggregate root");
                    }
                  }
                }
              }
              fail(
                  "Entities must not contain references to aggregate roots (reference by ID only).",
                  violations);
            })
        .selecting(
            "Non-interface classes anywhere under scan assignable to Entity but not to "
                + "AggregateRoot; records and abstract classes included.")
        .checking(
            "No instance state, including inherited state, arrays and nested generic arguments, involves AggregateRoot. Same-type references and interfaces extending the marker are included. Interfaces that do not extend the marker are invisible; references by id are valid.");
  }

  // ---------------------------------------------------------------------------------------------
  // Value Object pattern
  // ---------------------------------------------------------------------------------------------

  public static DcaRule valueObjectsContainNoEntities() {
    return DcaRule.check(
            "DCA-TAC-008",
            "Value Objects must not contain Aggregate Roots or Entities",
            "A Value Object is defined by its attributes; holding an object with identity would give"
                + " it a lifecycle it must not have",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass valueObject :
                  concreteClassesAssignableTo(arch, arch.layout().markers().is("value"))) {
                for (JavaField field : TypeInspection.instanceFields(valueObject)) {
                  for (JavaClass involved : TypeInspection.involvedTypes(field, valueObject)) {
                    if (isConcreteAggregateRoot(involved, arch.layout().markers())) {
                      violations.add(
                          fieldDescription(valueObject, field, involved)
                              + " which is an aggregate root");
                    }
                    if (isConcreteNonRootEntity(involved, arch.layout().markers())) {
                      violations.add(
                          fieldDescription(valueObject, field, involved) + " which is an entity");
                    }
                  }
                }
              }
              fail(
                  "Value Objects must only contain other Value Objects or primitives (Vernon's DDD).",
                  violations);
            })
        .selecting(
            "Non-interface classes anywhere under scan assignable to Value - records, enums "
                + "and hand-written classes alike.")
        .checking(
            "No instance state, including inherited state, arrays and nested generic arguments, involves AggregateRoot or Entity. Same-type references and interfaces extending the marker are included. Interfaces that do not extend the marker are invisible; references by id are valid.");
  }

  public static DcaRule valueObjectClassesAreFinal(DcaLayout layout) {
    return DcaRule.of(
            "DCA-TAC-009",
            "Value Object classes should be final (immutability)",
            "Value objects should be immutable (final classes) - Vernon's DDD recommendation",
            arch ->
                classes()
                    .that(arch.inDomainModel())
                    .and(arch.layout().markers().is("value"))
                    .and()
                    .areNotInterfaces()
                    .and()
                    .areNotRecords()
                    .and()
                    .areNotEnums()
                    .should()
                    .haveModifier(JavaModifier.FINAL)
                    .allowEmptyShould(true))
        .selecting(
            "Non-interface, non-record, non-enum classes in <module>.domain.model.. of every "
                + "module root that are assignable to Value.")
        .checking(
            "The class carries the final modifier. Records, interfaces and enums are not "
                + "selected, so a record value object always passes and an enum value object is "
                + "never reported - an enum with constant-specific class bodies is compiled "
                + "abstract and cannot be made final. A value object outside "
                + "<module>.domain.model.. is never reported, and an empty selection passes.");
  }

  public static DcaRule valueObjectFieldsAreFinal() {
    return DcaRule.check(
            "DCA-TAC-010",
            "Value Object fields must be final (shallow immutability)",
            "Records have implicitly final fields and enums are immutable by design; a hand-written"
                + " value class must make every instance field final itself",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass valueObject :
                  concreteClassesAssignableTo(arch, arch.layout().markers().is("value"))) {
                if (valueObject.isRecord() || valueObject.isEnum()) {
                  continue;
                }
                for (JavaField field : valueObject.getAllFields()) {
                  Set<JavaModifier> modifiers = field.getModifiers();
                  if (!modifiers.contains(JavaModifier.FINAL)
                      && !modifiers.contains(JavaModifier.STATIC)) {
                    violations.add(
                        valueObject.getName() + " has non-final field '" + field.getName() + "'");
                  }
                }
              }
              fail(
                  "Value Object fields must be final for shallow immutability (Vernon's DDD).",
                  violations);
            })
        .selecting(
            "Non-interface, non-record, non-enum classes anywhere under scan assignable to "
                + "Value.")
        .checking(
            "Every field - inherited ones included - is final or static. A non-final "
                + "instance field is reported; static fields are not part of the object's state "
                + "and pass.");
  }

  public static DcaRule valueObjectsHaveNoSetters() {
    return DcaRule.check(
            "DCA-TAC-011",
            "Value Objects must not have setter methods",
            "Value Objects are immutable; state changes produce a new instance instead of mutating",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass valueObject :
                  concreteClassesAssignableTo(arch, arch.layout().markers().is("value"))) {
                for (JavaMethod method : valueObject.getAllMethods()) {
                  if (isSetter(method)) {
                    violations.add(
                        valueObject.getName() + " has setter method '" + method.getName() + "'");
                  }
                }
              }
              fail(
                  "Value Objects must be immutable and should not have setter methods.",
                  violations);
            })
        .selecting(
            "Non-interface classes anywhere under scan assignable to Value - records and "
                + "enums included.")
        .checking(
            "No method - inherited ones included - is a setter: a name starting with set "
                + "followed by an upper-case letter, exactly one parameter and return type void, "
                + "regardless of visibility. A wither that returns a new instance is not a "
                + "setter.");
  }

  public static DcaRule valueObjectsAreRecordsOrHaveAttributeEquality() {
    return DcaRule.check(
            "DCA-TAC-012",
            "Value Objects must be records or immutable classes with attribute equality",
            "A record grants attribute-based equality for free; a hand-written Value Object class must"
                + " override equals and hashCode itself to compare by its attributes",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass valueObject :
                  concreteClassesAssignableTo(arch, arch.layout().markers().is("value"))) {
                if (valueObject.isRecord() || valueObject.isEnum()) {
                  continue;
                }
                if (!TypeInspection.declaresAttributeEquality(valueObject)) {
                  violations.add(
                      valueObject.getName()
                          + " is a non-record Value Object without its own equals(Object)/hashCode()");
                }
              }
              fail(
                  "Value Objects are records by preference; an immutable class is allowed, but it must"
                      + " implement attribute equality itself.",
                  violations);
            })
        .selecting(
            "Non-interface, non-record, non-enum classes anywhere under scan assignable to "
                + "Value.")
        .checking(
            "The class, or a superclass other than Object, overrides both boolean "
                + "equals(Object) and int hashCode() with exactly those signatures. An overload "
                + "such as equals(Money) does not count, and overriding only one of the two is "
                + "reported.");
  }

  // ---------------------------------------------------------------------------------------------
  // Repository pattern
  // ---------------------------------------------------------------------------------------------

  public static DcaRule repositoryInterfacesExtendMarker(DcaLayout layout) {
    return DcaRule.of(
            "DCA-TAC-013",
            "Repository Interfaces should extend Repository Marker Interface",
            "Repository interfaces should extend Repository marker interface",
            arch ->
                classes()
                    .that(arch.inApplication())
                    .and()
                    .areInterfaces()
                    .and()
                    .haveSimpleNameEndingWith(arch.layout().repositorySuffix())
                    .and()
                    .doNotHaveSimpleName(arch.layout().repositorySuffix())
                    .should(LayerConditions.be(arch.layout().markers().is("repository")))
                    .allowEmptyShould(true))
        .selecting(
            "Interfaces in <module>.application.. of every module root whose simple name "
                + "ends with Repository, the marker Repository itself excluded.")
        .checking(
            "The interface is assignable to the Repository marker. A *Repository interface "
                + "outside <module>.application.. is not selected; an empty selection passes.");
  }

  public static DcaRule repositoryInterfacesResideInSharedOutputPorts(DcaLayout layout) {
    return DcaRule.of(
            "DCA-TAC-014",
            "Repository interfaces must reside in the application layer (local to a use case or shared)",
            "Repository interfaces are output ports in the application layer (Hexagonal Architecture)",
            arch ->
                // areAssignableTo, not implement: ArchUnit's implement() matches non-interfaces
                // only.
                classes()
                    .that()
                    .areInterfaces()
                    .and(arch.layout().markers().is("repository"))
                    .and()
                    .doNotHaveSimpleName(arch.layout().repositorySuffix())
                    .should(LayerConditions.be(arch.inApplication()))
                    .allowEmptyShould(true))
        .selecting(
            "Interfaces anywhere under scan assignable to Repository, whatever their name, "
                + "the marker Repository itself excluded.")
        .checking(
            "The interface resides in <module>.application.. of some module root, "
                + "the shared kernel's included. Implementations are not selected; an empty "
                + "selection passes.");
  }

  public static DcaRule repositoryImplementationsResideInOutgoingAdapters(DcaLayout layout) {
    return DcaRule.of(
            "DCA-TAC-015",
            "Repository Implementations must reside in adapter.outgoing package",
            "Repository implementations are outgoing adapters in bounded contexts",
            arch ->
                classes()
                    .that()
                    .areNotInterfaces()
                    .and(arch.layout().markers().is("repository"))
                    .should(LayerConditions.be(arch.inOutgoingAdapter()))
                    .allowEmptyShould(true))
        .selecting(
            "Non-interface classes anywhere under scan assignable to Repository, abstract "
                + "base classes included.")
        .checking(
            "The class resides in <module>.adapter.outgoing.. of some module root. An "
                + "implementation in any other package under scan - a test double, say - is "
                + "reported; an empty selection passes. An implementation that carries the "
                + "repository role and is also named *Repository is reported by DCA-HEX-008 as "
                + "well: that rule finds unmarked implementations by name, and the two "
                + "populations overlap where a project does both.");
  }

  public static DcaRule repositoriesOnlyForAggregateRoots() {
    return DcaRule.check(
            "DCA-TAC-016",
            "Repositories must only exist for Aggregate Roots",
            "A repository is the collection of one aggregate type; a repository for an entity would"
                + " let callers bypass the root that guards the aggregate's invariants",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass repository : repositoryInterfaces(arch)) {
                String repoName = repository.getSimpleName();
                if (!repoName.endsWith(arch.layout().repositorySuffix())) {
                  continue;
                }
                Optional<JavaType> bound =
                    boundAggregateArgument(repository, arch.layout().markers().repository());
                if (bound.isPresent()) {
                  if (bound.get() instanceof JavaTypeVariable) {
                    // A generic intermediate port binds no aggregate of its own.
                    continue;
                  }
                  JavaClass aggregate = bound.get().toErasure();
                  if (!arch.layout().markers().is("aggregateRoot").test(aggregate)) {
                    violations.add(
                        repository.getName()
                            + " binds "
                            + aggregate.getName()
                            + " which does not implement AggregateRoot");
                  } else if (!repoName.equals(
                      aggregate.getSimpleName() + arch.layout().repositorySuffix())) {
                    violations.add(
                        repository.getName()
                            + " binds "
                            + aggregate.getName()
                            + " but is named "
                            + repoName
                            + " - name it "
                            + aggregate.getSimpleName()
                            + arch.layout().repositorySuffix());
                  }
                  continue;
                }
                String aggregateName =
                    repoName.substring(
                        0, repoName.length() - arch.layout().repositorySuffix().length());
                String context = arch.rootContextPackage(repository.getPackageName());
                List<JavaClass> candidates =
                    arch.classes().stream()
                        .filter(c -> c.getSimpleName().equals(aggregateName))
                        .filter(
                            c ->
                                context == null
                                    || context.equals(arch.rootContextPackage(c.getPackageName())))
                        .collect(Collectors.toList());
                if (candidates.isEmpty()) {
                  violations.add(
                      repository.getName()
                          + " refers to '"
                          + aggregateName
                          + "' which cannot be resolved in its bounded context ("
                          + (context == null ? "outside base package" : context)
                          + ") - name the repository after the aggregate root it manages");
                  continue;
                }
                for (JavaClass candidate : candidates) {
                  if (!arch.layout().markers().is("aggregateRoot").test(candidate)) {
                    violations.add(
                        repository.getName()
                            + " exists for "
                            + candidate.getName()
                            + " which does not implement AggregateRoot");
                  }
                }
              }
              fail(
                  "Repositories should only exist for Aggregate Roots, not for Entities (DDD pattern).",
                  violations);
            })
        .selecting(
            "Interfaces anywhere under scan assignable to Repository whose simple name ends "
                + "with Repository, the marker Repository itself excluded.")
        .checking(
            "The aggregate is read from the type argument the interface binds: the first argument"
                + " of the parameterised Repository marker it extends, or of an intermediate port"
                + " that is itself assignable to the marker. That type must be assignable to"
                + " AggregateRoot, and the interface's simple name must be that type's simple name"
                + " plus 'Repository' - so a repository bound to one aggregate and named after"
                + " another is reported. An unresolved type argument is skipped: a generic"
                + " intermediate port such as AuditedRepository<T, ID> binds no aggregate of its"
                + " own. When the marker is not generic or is used raw, the aggregate is resolved"
                + " by name instead: among all classes under scan with the interface's simple name"
                + " minus 'Repository' and in the same context - the nearest enclosing package"
                + " annotated with @BoundedContext or @SharedKernel, falling back to the first"
                + " segment below the base package; anywhere when the interface lies outside the"
                + " base package - at least one must exist and every one must be assignable to"
                + " AggregateRoot. The interface's methods play no role.",
            "name the repository after the aggregate root it binds");
  }

  public static DcaRule repositoriesReturnNoNonRootEntities() {
    return DcaRule.check(
            "DCA-TAC-017",
            "Repository methods must not return non-root Entities",
            "A caller receiving an Entity that is not an Aggregate Root could mutate part of an"
                + " aggregate without passing its root, so the root's invariants would never run",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass repository : repositoryInterfaces(arch)) {
                for (JavaMethod method : repository.getMethods()) {
                  for (JavaClass type : TypeInspection.involvedTypes(method.getReturnType())) {
                    if (arch.layout().markers().is("entity").test(type)
                        && !arch.layout().markers().is("aggregateRoot").test(type)) {
                      violations.add(
                          repository.getName()
                              + "."
                              + method.getName()
                              + " exposes "
                              + type.getName()
                              + ", an Entity that is not an Aggregate Root");
                    }
                  }
                }
              }
              fail(
                  "Repository methods must not expose an Entity that is not an Aggregate Root: a caller"
                      + " could mutate part of an aggregate without passing its root (DDD pattern).",
                  violations);
            })
        .selecting(
            "Interfaces anywhere under scan assignable to Repository, the marker Repository "
                + "itself excluded.")
        .checking(
            "No return type of a method declared on the interface itself - walked through "
                + "raw type, array component, generic type arguments and wildcard bounds, so "
                + "Optional<T>, List<T> and Map<K,V> are seen through - involves a class "
                + "assignable to Entity that is not also assignable to AggregateRoot. Inherited "
                + "methods and parameter types are not inspected.");
  }

  // ---------------------------------------------------------------------------------------------
  // Store pattern (Repository's sibling for non-aggregate operational data)
  // ---------------------------------------------------------------------------------------------

  public static DcaRule storeInterfacesExtendStoreMarker() {
    return DcaRule.of(
            "DCA-TAC-018",
            "Store interfaces must extend the Store marker, not Repository",
            "Stores extend the Store marker; Repository is reserved for Aggregate Roots",
            arch ->
                classes()
                    .that()
                    .areInterfaces()
                    .and()
                    .haveSimpleNameEndingWith(arch.layout().storeSuffix())
                    .and()
                    .doNotHaveSimpleName(arch.layout().storeSuffix())
                    .and()
                    .doNotHaveFullyQualifiedName(arch.layout().markers().store())
                    .and(DescribedPredicate.not(arch.inAdapter()))
                    .and(DescribedPredicate.not(arch.inInfrastructure()))
                    .should(LayerConditions.be(arch.layout().markers().is("store")))
                    .andShould(LayerConditions.notBe(arch.layout().markers().is("repository")))
                    .allowEmptyShould(true))
        .selecting(
            "Interfaces under scan whose simple name ends with Store, the marker Store itself"
                + " and the type the store role names excluded, outside every adapter and"
                + " infrastructure package - an interface there is an adapter's own abstraction,"
                + " never a port.")
        .checking(
            "The interface is assignable to the Store marker and not assignable to "
                + "Repository; both must hold. An interface not named *Store is never reported; "
                + "an empty selection passes.");
  }

  public static DcaRule storeInterfacesResideInSharedOutputPorts(DcaLayout layout) {
    return DcaRule.of(
            "DCA-TAC-019",
            "Store interfaces must reside in the application layer (local to a use case or shared)",
            "Store interfaces are output ports in the application layer (Hexagonal Architecture)",
            arch ->
                classes()
                    .that()
                    .areInterfaces()
                    .and(arch.layout().markers().is("store"))
                    .and()
                    .doNotHaveSimpleName(arch.layout().storeSuffix())
                    .should(LayerConditions.be(arch.inApplication()))
                    .allowEmptyShould(true))
        .selecting(
            "Interfaces anywhere under scan assignable to Store, whatever their name, the "
                + "marker Store itself excluded.")
        .checking(
            "The interface resides in <module>.application.. of some module root, "
                + "the shared kernel's included. Implementations are not selected; an empty "
                + "selection passes.");
  }

  public static DcaRule storeImplementationsResideInOutgoingAdapters(DcaLayout layout) {
    return DcaRule.of(
            "DCA-TAC-020",
            "Store implementations must reside in the adapter.outgoing package",
            "Store implementations are outgoing adapters in bounded contexts",
            arch ->
                classes()
                    .that()
                    .areNotInterfaces()
                    .and(arch.layout().markers().is("store"))
                    .should(LayerConditions.be(arch.inOutgoingAdapter()))
                    .allowEmptyShould(true))
        .selecting(
            "Non-interface classes anywhere under scan assignable to Store, abstract base "
                + "classes included.")
        .checking(
            "The class resides in <module>.adapter.outgoing.. of some module root; an empty "
                + "selection passes.");
  }

  public static DcaRule storeInterfacesHaveNoRepositorySemantics() {
    return DcaRule.check(
            "DCA-TAC-021",
            "Store interfaces must not declare save or delete methods",
            "save/delete are Repository semantics; a Store that has them is a Repository wearing the"
                + " wrong name, and the stored object should then be an Aggregate Root",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass store : storeInterfaces(arch)) {
                for (JavaMethod method : store.getMethods()) {
                  if (REPOSITORY_METHOD_NAMES.contains(
                      method.getName().toLowerCase(java.util.Locale.ROOT))) {
                    violations.add(
                        store.getFullName()
                            + "."
                            + method.getName()
                            + "() - Repository semantics on a Store");
                  }
                }
              }
              fail(
                  "Store interfaces use record/count/exists semantics, not save/delete."
                      + " Fix: rename to *Repository if the stored object is an Aggregate Root,"
                      + " otherwise rename the methods to record(...), count(...), exists(...).",
                  violations);
            })
        .selecting(
            "Interfaces anywhere under scan assignable to Store, the marker Store itself "
                + "excluded.")
        .checking(
            "No method declared on the interface itself is named save, deleteById, delete "
                + "or one of their asynchronous forms saveAsync, deleteByIdAsync, "
                + "deleteAsync - matched by name alone, parameters and return type "
                + "disregarded and case ignored, so both languages match the same six names. Inherited methods "
                + "are not inspected, and no particular vocabulary (record, count, exists) "
                + "is required. The six names are fixed and are not part of the marker "
                + "roles: a vocabulary that writes under another name is selected and then "
                + "found to declare no write.");
  }

  /**
   * The aggregate's sibling of DCA-TAC-005: an entity is guarded by its root, the root guards
   * itself by naming the ways it comes into being.
   */
  public static DcaRule aggregateRootsHaveNoPublicConstructors() {
    return DcaRule.check(
            "DCA-TAC-023",
            "Aggregate Roots must not declare public constructors",
            "An aggregate comes into being in two ways - created as a business fact or reconstituted"
                + " from storage - and each is a named factory method. A public constructor is a"
                + " third, unnamed way that skips the creation invariants and the event creation"
                + " raises",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass root : aggregateRootClasses(arch)) {
                for (var constructor : root.getConstructors()) {
                  if (constructor.getModifiers().contains(JavaModifier.PUBLIC)) {
                    violations.add(
                        root.getName()
                            + " declares public constructor "
                            + constructor.getFullName());
                  }
                }
              }
              fail(
                  "Aggregate Roots are created and reconstituted through named factory methods."
                      + " Fix: make the constructor private and add a static create(...) for a new"
                      + " aggregate and a static reconstitute(...) for the outgoing adapter that"
                      + " loads one.",
                  violations);
            })
        .selecting(
            "Concrete, non-record classes anywhere under scan assignable to AggregateRoot. Abstract"
                + " base classes are not selected - their constructors are reachable only from a"
                + " subclass. Records are not selected: the language fixes a record's canonical"
                + " constructor at the record's own visibility, so a record root guards its"
                + " invariants in that constructor instead.")
        .checking(
            "No constructor declared by the class itself is public. Private, package-private and"
                + " protected constructors pass - a persistence framework that needs a no-argument"
                + " constructor gets a non-public one. Who calls the factory methods is not"
                + " checked. An empty selection passes.");
  }

  /**
   * DCA-TAC-024. Two factories with one parameter signature take the same input and differ only in
   * the checks they run - the caller has to guess which. The neutral {@code of} is the one that
   * names no origin; two named factories with equal parameters ({@code fromInput(String)}, {@code
   * fromStored(String)}) name theirs and pass.
   */
  public static DcaRule valueObjectsHaveOneFactoryPerOrigin() {
    return DcaRule.check(
            "DCA-TAC-024",
            "Value Objects must not declare a neutral factory beside an origin factory with the same parameters",
            "A value built from input and a value rebuilt from storage are two origins with"
                + " different checks - validated and derived on the way in, taken as given on the"
                + " way back - and each has its own named factory. A second factory that takes the"
                + " same parameters, such as a neutral of(...) beside them, leaves the caller to"
                + " guess which checks run",
            arch -> {
              List<String> violations = new ArrayList<>();
              for (JavaClass value :
                  concreteClassesAssignableTo(arch, arch.layout().markers().is("value"))) {
                java.util.Map<List<String>, List<String>> bySignature =
                    new java.util.LinkedHashMap<>();
                for (JavaMethod method : value.getMethods()) {
                  Set<JavaModifier> modifiers = method.getModifiers();
                  if (modifiers.contains(JavaModifier.PUBLIC)
                      && modifiers.contains(JavaModifier.STATIC)
                      && !modifiers.contains(JavaModifier.SYNTHETIC)
                      && method.getRawReturnType().equals(value)
                      && !isEnumValueOf(value, method)) {
                    List<String> signature =
                        method.getRawParameterTypes().stream().map(JavaClass::getName).toList();
                    bySignature
                        .computeIfAbsent(signature, key -> new ArrayList<>())
                        .add(method.getName());
                  }
                }
                bySignature.forEach(
                    (signature, factories) -> {
                      if (factories.size() > 1 && factories.contains("of")) {
                        violations.add(
                            value.getName()
                                + " has "
                                + factories.size()
                                + " factories taking ("
                                + String.join(", ", signature)
                                + "): "
                                + String.join(", ", factories.stream().sorted().toList()));
                      }
                    });
              }
              fail(
                  "Value Objects must not declare a neutral factory beside an origin factory with the same parameters. Fix: remove the neutral of(...) and"
                      + " keep one named factory for each origin - from input, from storage.",
                  violations);
            })
        .experimental()
        .selecting(
            "Non-interface classes anywhere under scan assignable to Value - records, enums and"
                + " hand-written classes alike - and their public static methods whose raw return"
                + " type is the class itself.")
        .checking(
            "No factory named of takes the same raw parameter types, in the same sequence, as"
                + " another of these factories. Two named factories with equal parameters"
                + " (fromInput(String), fromStored(String)) name their origins and pass; factories"
                + " with different parameters pass, as do constructors, which are not"
                + " factories by this rule, static methods returning another type, and the"
                + " valueOf(String) the language declares on an enum. Whether a"
                + " factory's name says its origin is not checked. An empty selection passes.",
            "remove the neutral of(...) and keep one named factory for each origin - from input,"
                + " from storage");
  }

  /** The types a domain wraps in a value object instead of holding them bare. */
  private static final Set<String> BARE_TYPES =
      Set.of(
          "java.lang.String",
          "boolean",
          "java.lang.Boolean",
          "byte",
          "java.lang.Byte",
          "short",
          "java.lang.Short",
          "int",
          "java.lang.Integer",
          "long",
          "java.lang.Long",
          "float",
          "java.lang.Float",
          "double",
          "java.lang.Double",
          "char",
          "java.lang.Character",
          "java.time.Instant",
          "java.time.LocalDate",
          "java.time.LocalDateTime",
          "java.time.LocalTime",
          "java.time.OffsetDateTime",
          "java.time.ZonedDateTime",
          "java.util.Date",
          "java.util.UUID");

  /** The methods every class has from the platform; their signatures are not the model's. */
  private static final Set<String> PLATFORM_METHODS =
      Set.of("equals", "hashCode", "toString", "compareTo");

  /**
   * DCA-TAC-025. A string, a number or a moment that means something in the domain carries its
   * rules in a value object of its own - a postal code, a quantity, a moment. Held bare, its rules
   * are repeated wherever it is used, or nowhere. A single yes/no fact is the exception: the domain
   * type keeps it in a boolean field, is told to change it and answers it with a predicate; only a
   * boolean parameter - a flag argument - is reported. The factory that rebuilds a stored object
   * hands that fact back to it and may take the boolean.
   */
  public static DcaRule domainHoldsNoBarePrimitives() {
    return DcaRule.check(
            "DCA-TAC-025",
            "Domain types must not hold bare primitives, strings or time types; a boolean only as a"
                + " field or a predicate",
            "A value with rules of its own - a postal code, a quantity, a moment, an identifier -"
                + " is a value object; held as a bare String, int, Instant or UUID its validation is"
                + " repeated at every use or missing. A value object with several components holds"
                + " value objects too; only a wrapper - a value of exactly one component - holds the"
                + " primitive it wraps. A single yes/no fact may stay a boolean field: the type is"
                + " told (complete()) and answers (isCompleted()). A boolean parameter is a flag"
                + " argument - setCompleted(true) lets the caller set the state instead of"
                + " triggering the behaviour - except in the factory that rebuilds a stored object,"
                + " which hands the stored fact back to the type that holds it. Three or more"
                + " states, or transitions with rules, are an enum or a value",
            arch -> {
              DcaMarkers markers = arch.layout().markers();
              Set<String> reconstituting =
                  arch.layout().reconstitutingFactories().stream()
                      .map(name -> name.toLowerCase(java.util.Locale.ROOT))
                      .collect(java.util.stream.Collectors.toSet());
              Set<String> buildingBlocks = buildingBlockTypes(markers);
              List<String> violations = new ArrayList<>();
              for (JavaClass type :
                  classesMatching(
                      arch,
                      c ->
                          arch.inDomain().test(c)
                              && !c.getModifiers().contains(JavaModifier.SYNTHETIC))) {
                if (isWrapperValue(type, markers)
                    || isFailure(type, markers)
                    || nestedInWrapperOrValue(type, markers)) {
                  continue;
                }
                List<String> bare = new ArrayList<>();
                String negation = booleanInDisguise(type);
                if (negation != null) {
                  bare.add(negation);
                }
                Set<String> exemptAccessors = new java.util.HashSet<>();
                for (JavaMethod method : type.getMethods()) {
                  if (implementsBuildingBlock(type, method, buildingBlocks)) {
                    exemptAccessors.add(method.getName());
                  }
                }
                Set<String> reportedFields = new java.util.HashSet<>();
                for (JavaField field : type.getFields()) {
                  if (field.getModifiers().contains(JavaModifier.STATIC)
                      || field.getModifiers().contains(JavaModifier.SYNTHETIC)
                      || exemptAccessors.contains(field.getName())) {
                    continue;
                  }
                  if (isBoolean(field.getRawType())) {
                    if (field.getModifiers().contains(JavaModifier.PUBLIC)
                        && !field.getModifiers().contains(JavaModifier.FINAL)) {
                      bare.add(
                          "field "
                              + field.getName()
                              + " is a public boolean anyone may set - a flag argument");
                    }
                    continue;
                  }
                  String found = bareTypesIn(field.getType());
                  if (!found.isEmpty()) {
                    bare.add("field " + field.getName() + " is " + found);
                    reportedFields.add(field.getName());
                  }
                }
                for (JavaMethod method : type.getMethods()) {
                  Set<JavaModifier> modifiers = method.getModifiers();
                  if (modifiers.contains(JavaModifier.SYNTHETIC)
                      || modifiers.contains(JavaModifier.BRIDGE)
                      || PLATFORM_METHODS.contains(method.getName())
                      || isEnumImplicit(type, method)
                      || exemptAccessors.contains(method.getName())) {
                    continue;
                  }
                  boolean accessorOfReportedField =
                      method.getRawParameterTypes().isEmpty()
                          && reportedFields.contains(method.getName());
                  boolean predicate = isBoolean(method.getRawReturnType());
                  String returned = bareTypesIn(method.getReturnType());
                  if (!returned.isEmpty() && !accessorOfReportedField && !predicate) {
                    bare.add(method.getName() + "() returns " + returned);
                  }
                  boolean rebuilds = isReconstitutingFactory(type, method, reconstituting);
                  List<JavaType> parameters = method.getParameterTypes();
                  for (int i = 0; i < parameters.size(); i++) {
                    if (rebuilds && isBoolean(method.getRawParameterTypes().get(i))) {
                      continue;
                    }
                    String taken = bareTypesIn(parameters.get(i));
                    if (!taken.isEmpty()) {
                      bare.add(
                          method.getName() + "(...) takes " + taken + " as parameter " + (i + 1));
                    }
                  }
                }
                if (!bare.isEmpty()) {
                  violations.add(
                      type.getName()
                          + ": "
                          + String.join("; ", bare.stream().sorted().toList())
                          + (instanceFieldCount(type) == 1 && !reportedFields.isEmpty()
                              ? " - it has one field: mark it as a value or an id ("
                                  + markers.marker("value")
                                  + ") to count as a wrapper"
                              : ""));
                }
              }
              fail(
                  "Domain types must not hold bare primitives, strings or time types; a boolean only"
                      + " as a field or a predicate. Fix: wrap each in a value object that carries its"
                      + " rules - a value of one component may hold the primitive it wraps; replace a"
                      + " boolean parameter by a method that names the behaviour.",
                  violations);
            })
        .experimental()
        .selecting(
            "Classes, records, enums and interfaces in <module>.domain.. of every module root, the"
                + " shared kernel's domain included - their instance fields and their methods,"
                + " private ones included; constructors are not selected, the fields they fill are."
                + " Not selected: a wrapper value - a type assignable to the value or the id role"
                + " with exactly one instance field - with everything it declares; a type declared"
                + " inside a value or an id, such as the value's own error shapes, which carry the"
                + " input it refused; a failure - a type of the domain-exception or use-case-exception"
                + " role; synthetic and"
                + " bridge members; equals, hashCode, toString and compareTo; the values() and"
                + " valueOf(String) the language declares on an enum; a method that implements a"
                + " method of a building block, such as a domain event's occurredOn() or a"
                + " specification's isSatisfiedBy, and the field of the same name behind it. A field"
                + " whose type is boolean or Boolean - a single yes/no fact - and a boolean return -"
                + " a question to the object, a predicate - pass; a boolean parameter and a public"
                + " non-final boolean field, flag arguments, do not. A boolean parameter of the"
                + " factory that rebuilds a stored object - a static method returning its own"
                + " type and named as configured, reconstitute or restore by default, case"
                + " ignored - passes.")
        .checking(
            "No selected field, return type or parameter type involves String, a primitive or its"
                + " box, or a point in time (java.time.Instant, LocalDate, LocalDateTime, LocalTime,"
                + " OffsetDateTime, ZonedDateTime, java.util.Date), nor a bare java.util.UUID - an"
                + " identifier says whose it is through a typed id - generic type arguments"
                + " included, so List<String> counts. BigDecimal, BigInteger, Duration and the"
                + " project's own types pass. A field typed boolean or Boolean and a method"
                + " returning one pass; a boolean among the parameters is a flag argument and"
                + " counts - except in the reconstituting factory, whose other parameters are"
                + " checked like any other - and so do a public non-final boolean field, which anyone may set, and"
                + " a List<Boolean> field. A value object with several components is checked"
                + " like any other type: each component is a value object itself. A record's"
                + " accessor is not reported again beside its field. A reported type with exactly one"
                + " instance field that is no value or id is told to carry the value or id role to"
                + " count as a wrapper. A domain enum with exactly two constants that name one fact"
                + " and its negation is a boolean in disguise and is reported where it is declared:"
                + " the pairs YES/NO, TRUE/FALSE, ON/OFF, PRESENT/ABSENT, ENABLED/DISABLED, and any"
                + " X with NOT_X, NO_X, NON_X or UN_X / UNX (compared case-insensitively, underscores"
                + " ignored). A two-constant enum whose constants have names of their own (for"
                + " example OPEN/CLOSED) passes. An empty selection passes.",
            "wrap the primitive in a value object that carries its rules; a value of one"
                + " component may hold it; a boolean parameter becomes a method that names the"
                + " behaviour - complete() instead of setCompleted(true)");
  }

  // ---------------------------------------------------------------------------------------------
  // Ownership
  // ---------------------------------------------------------------------------------------------

  /**
   * DCA-TAC-026. An aggregate that belongs to someone is found through its owner: its repository
   * offers a lookup by the aggregate's id and the owner's id, so a use case acting for a caller
   * never has to load it by id alone.
   */
  public static DcaRule ownedAggregatesAreLoadedThroughTheirOwner() {
    return DcaRule.check(
            "DCA-TAC-026",
            "The repository of an owned aggregate declares a lookup by the aggregate's id and the"
                + " owner's id",
            "An object loaded by its id alone is reachable by anyone who knows or guesses the id -"
                + " the insecure direct object reference of broken access control (OWASP Top 10,"
                + " A01). An aggregate marked as owned belongs to someone; its repository offers a"
                + " lookup scoped to the owner, so a use case acting for a caller can load it"
                + " through the caller and an unscoped lookup is never the only way in. Whether the"
                + " use case calls the scoped lookup, and whether it proved the caller's right to a"
                + " change of owner, is logic the rule does not see",
            arch -> {
              DcaMarkers markers = arch.layout().markers();
              List<String> violations = new ArrayList<>();
              List<JavaClass> repositories = repositoryInterfaces(arch);
              for (JavaClass aggregate : ownedAggregateRoots(arch)) {
                Optional<JavaType> owner =
                    TypeInspection.typeArgument(aggregate, markers.owned(), 0);
                if (owner.isEmpty() || owner.get() instanceof JavaTypeVariable) {
                  violations.add(
                      aggregate.getName()
                          + " is owned but names no owner id type - bind "
                          + simpleName(markers.owned())
                          + " to the owner's id type");
                  continue;
                }
                JavaClass ownerId = owner.get().toErasure();
                for (JavaClass repository : repositoriesOf(aggregate, repositories, arch)) {
                  JavaClass aggregateId =
                      aggregateIdOf(aggregate, repository, markers).orElse(null);
                  boolean scoped =
                      repository.getAllMethods().stream()
                          .anyMatch(
                              method ->
                                  isScopedLookup(method, aggregate, aggregateId, ownerId, markers));
                  if (!scoped) {
                    violations.add(
                        repository.getName()
                            + " declares no lookup taking "
                            + (aggregateId == null
                                ? "the aggregate's id"
                                : aggregateId.getSimpleName())
                            + " and "
                            + ownerId.getSimpleName()
                            + " for the owned aggregate "
                            + aggregate.getName());
                  }
                }
              }
              fail(
                  "The repository of an owned aggregate must declare a lookup by the aggregate's id"
                      + " and the owner's id, so the aggregate is never reachable by its id alone."
                      + " Fix: add a method such as findByIdForOwner(id, ownerId) returning the"
                      + " aggregate, and load it through that method wherever a caller is known.",
                  violations);
            })
        .experimental()
        .selecting(
            "Concrete classes anywhere under scan assignable to both the owned role (by default"
                + " Owned of the building blocks) and the aggregate-root role, each with the"
                + " repository interfaces that bind it: the first type argument of the repository"
                + " marker or of an intermediate port assignable to it, or - where the binding is"
                + " raw - the interface in the same context named after the aggregate plus the"
                + " repository suffix. An owned aggregate without a repository is not selected.")
        .checking(
            "The owner id type is the type argument the aggregate binds on the owned marker,"
                + " through its interfaces and superclasses; an aggregate that leaves it raw or a"
                + " type variable is reported. The aggregate's id type is the second type argument"
                + " of the repository's binding, or else the return type of the aggregate's id()."
                + " At least one method of the repository, inherited ones included, takes a"
                + " parameter whose raw type is the aggregate's id type and a further parameter"
                + " whose raw type is the owner id type - in either position, under any name, other"
                + " parameters allowed - and returns a type that involves the aggregate: the"
                + " aggregate itself, an Optional of it or another container, a nullable return"
                + " included. A method that answers only yes or no does not count. Where the id"
                + " type cannot be resolved, any parameter assignable to the id role stands for"
                + " it. Whether a use case calls the scoped lookup or the unscoped findById is not"
                + " checked; a generic intermediate port whose parameters are type variables is"
                + " not seen through. An empty selection passes.",
            "add a lookup such as findByIdForOwner(id, ownerId) to the aggregate's repository and"
                + " load the aggregate through it wherever a caller is known");
  }

  // ---------------------------------------------------------------------------------------------
  // Domain gateway
  // ---------------------------------------------------------------------------------------------

  /** The roles of the model types that receive a gateway only as a parameter. */
  private static final List<String> GATEWAY_FREE_ROLES =
      List.of("aggregateRoot", "entity", "value", "factory", "specification");

  /**
   * DCA-TAC-027. An aggregate, entity, value, factory or specification receives a domain gateway
   * only as a method parameter: it never holds one, never looks one up and never builds one.
   */
  public static DcaRule modelTypesReceiveADomainGatewayOnlyAsAParameter() {
    return DcaRule.check(
            "DCA-TAC-027",
            "Aggregates, entities, values, factories and specifications receive a domain gateway"
                + " only as a parameter",
            "A domain gateway only reads: it supplies a fact the model does not hold or a"
                + " computation bound to a technology. A model method that needs it takes it as a"
                + " parameter, so the dependency stands in the signature and the caller - a domain"
                + " service or the use case - decides which implementation answers. A gateway held"
                + " in a field makes the model stateful towards the outside and survives into every"
                + " later call; a gateway looked up from a registry or built in place is a hidden"
                + " dependency no signature shows. The service-locator form - a static registry the"
                + " model asks for its services - is the one this rule rejects",
            arch -> {
              DcaMarkers markers = arch.layout().markers();
              DescribedPredicate<JavaClass> gateway = markers.is("domainGateway");
              Predicate<JavaClass> isGateway = c -> gateway.test(c.getBaseComponentType());
              List<String> violations = new ArrayList<>();
              for (JavaClass type :
                  classesMatching(
                      arch,
                      c ->
                          !c.isInterface()
                              && !gateway.test(c)
                              && GATEWAY_FREE_ROLES.stream()
                                  .anyMatch(role -> markers.is(role).test(c)))) {
                for (JavaField field : type.getFields()) {
                  TypeInspection.involvedTypes(field, type).stream()
                      .filter(isGateway)
                      .findFirst()
                      .ifPresent(
                          involved ->
                              violations.add(
                                  fieldDescription(type, field, involved)
                                      + " - a held domain gateway"));
                }
                for (JavaMethod method : type.getMethods()) {
                  if (TypeInspection.involvedTypes(method.getReturnType()).stream()
                      .anyMatch(isGateway)) {
                    violations.add(
                        type.getName()
                            + "."
                            + method.getName()
                            + "() returns a domain gateway - a locator for its callers");
                  }
                }
                type.getMethodCallsFromSelf().stream()
                    .filter(call -> !isGateway.test(call.getTargetOwner()))
                    .filter(call -> isGateway.test(call.getTarget().getRawReturnType()))
                    .map(
                        call ->
                            call.getOrigin().getFullName()
                                + " obtains a domain gateway from "
                                + call.getTargetOwner().getName()
                                + "."
                                + call.getName()
                                + "()")
                    .forEach(violations::add);
                type.getFieldAccessesFromSelf().stream()
                    .filter(access -> !access.getTargetOwner().equals(type))
                    .filter(access -> isGateway.test(access.getTarget().getRawType()))
                    .map(
                        access ->
                            access.getOrigin().getFullName()
                                + " obtains a domain gateway from the field "
                                + access.getTargetOwner().getName()
                                + "."
                                + access.getName())
                    .forEach(violations::add);
                type.getConstructorCallsFromSelf().stream()
                    .filter(call -> gateway.test(call.getTargetOwner()))
                    .map(
                        call ->
                            call.getOrigin().getFullName()
                                + " constructs the domain gateway "
                                + call.getTargetOwner().getName())
                    .forEach(violations::add);
              }
              fail(
                  "Aggregates, entities, values, factories and specifications must receive a"
                      + " domain gateway only as a method parameter - never hold it, look it up or"
                      + " build it.",
                  violations.stream().distinct().sorted().toList());
            })
        .experimental()
        .selecting(
            "Non-interface classes anywhere under scan assignable to the aggregate-root, entity,"
                + " value, factory or specification role, abstract ones included; a class that is"
                + " itself assignable to the domain-gateway role is not selected.")
        .checking(
            "A type assignable to the domain-gateway role (by default DomainGateway of the"
                + " building blocks) appears in none of these places: a field the class declares,"
                + " static ones included, through its type, arrays or generic arguments; the"
                + " return type of a method the class declares, generic arguments included; a"
                + " method the class calls on another type whose raw return type is a gateway - a"
                + " registry or locator lookup; a field of another type the class reads whose raw"
                + " type is a gateway; a constructor of a gateway implementation the class calls. A"
                + " gateway taken as a constructor or method parameter and the calls made on it"
                + " pass - a constructor that keeps it in a field is reported for the field."
                + " Inherited fields are reported on the class that declares them. A domain service"
                + " and the application may use the gateway freely. An empty selection passes.",
            "take the gateway as a parameter of the method that needs it, and let the domain"
                + " service or the use case pass it in");
  }

  // ---------------------------------------------------------------------------------------------
  // The cut of the domain model along aggregate boundaries
  // ---------------------------------------------------------------------------------------------

  public static DcaRule aggregateRootsLiveInAPackageOfTheirOwn() {
    return DcaRule.check(
            "DCA-TAC-028",
            "Every aggregate root lives in a package of its own below the model package",
            "The model package is cut along the consistency boundaries: one sub-package per"
                + " aggregate holds its root, its entities, the values only it uses, its factories, its"
                + " domain events, the specifications over it and its domain exceptions. A reader finds an aggregate by its package, and what belongs to two"
                + " aggregates shows itself by sitting above them. Two roots in one package, or a"
                + " root loose in the model package, blur the boundary the transaction keeps",
            arch -> {
              ModelPackages cut = new ModelPackages(arch);
              DcaMarkers markers = arch.layout().markers();
              List<String> violations = new ArrayList<>();
              java.util.Map<String, List<String>> rootsByPackage = new java.util.TreeMap<>();
              for (JavaClass root :
                  classesMatching(arch, c -> ModelPackages.isAggregateRoot(c, markers))) {
                if (cut.inModelPackageItself(root)) {
                  violations.add(
                      root.getName()
                          + " sits directly in the model package "
                          + root.getPackageName());
                } else {
                  cut.subPackage(root)
                      .ifPresent(
                          p ->
                              rootsByPackage
                                  .computeIfAbsent(p, k -> new ArrayList<>())
                                  .add(root.getName()));
                }
              }
              rootsByPackage.forEach(
                  (pkg, roots) -> {
                    if (roots.size() > 1) {
                      violations.add(
                          "the aggregate package "
                              + pkg
                              + " holds several aggregate roots: "
                              + roots.stream().sorted().collect(Collectors.joining(", ")));
                    }
                  });
              fail(
                  "Every aggregate root must live in a package of its own below the model package.",
                  violations.stream().sorted().toList());
            })
        .experimental()
        .selecting(
            "Concrete classes assignable to the aggregate-root role that the layout places in a"
                + " domain model - the configured model sub-package of a domain layer, at any"
                + " depth. A root outside the domain model is not selected.")
        .checking(
            "No selected root sits directly in its model package, and no two roots share the"
                + " sub-package directly below the model package - their aggregate package. A"
                + " root deeper inside its aggregate package belongs to that package. Roots of"
                + " different contexts never share a model package. An empty selection passes.",
            "move each aggregate root with its entities, the values only it uses, its factories,"
                + " its domain events, the specifications over it and its domain exceptions into a package of its own below the model package, named after the"
                + " aggregate");
  }

  public static DcaRule entitiesLiveInThePackageOfTheirAggregate() {
    return DcaRule.check(
            "DCA-TAC-029",
            "An entity lives in the package of its aggregate root",
            "An entity has no life outside its aggregate: the root guards its invariants and the"
                + " repository loads and saves it with the root. Its place in the code says the"
                + " same - the aggregate package of the root that holds it. An entity elsewhere"
                + " reads as shared, and an entity two aggregates hold is one aggregate too many",
            arch -> {
              ModelPackages cut = new ModelPackages(arch);
              DcaMarkers markers = arch.layout().markers();
              java.util.Map<JavaClass, java.util.Set<String>> holders = new java.util.HashMap<>();
              for (JavaClass root :
                  classesMatching(arch, c -> ModelPackages.isAggregateRoot(c, markers))) {
                Optional<String> rootPackage = cut.subPackage(root);
                if (rootPackage.isEmpty() || cut.inModelPackageItself(root)) {
                  continue;
                }
                java.util.Deque<JavaClass> open = new java.util.ArrayDeque<>(List.of(root));
                java.util.Set<JavaClass> seen = new java.util.HashSet<>();
                while (!open.isEmpty()) {
                  JavaClass holder = open.pop();
                  if (!seen.add(holder)) {
                    continue;
                  }
                  for (JavaField field : TypeInspection.instanceFields(holder)) {
                    for (JavaClass involved : TypeInspection.involvedTypes(field, holder)) {
                      if (isConcreteNonRootEntity(involved, markers) && !involved.isInterface()) {
                        holders
                            .computeIfAbsent(involved, k -> new java.util.TreeSet<>())
                            .add(rootPackage.get());
                        open.push(involved);
                      }
                    }
                  }
                }
              }
              List<String> violations = new ArrayList<>();
              for (JavaClass entity : nonRootEntities(arch)) {
                if (entity.isInterface() || cut.modelPackage(entity).isEmpty()) {
                  continue;
                }
                java.util.Set<String> owners = holders.getOrDefault(entity, java.util.Set.of());
                Optional<String> own = cut.subPackage(entity);
                if (owners.size() > 1) {
                  violations.add(
                      entity.getName()
                          + " is held by the aggregates of several packages: "
                          + String.join(", ", owners));
                } else if (owners.size() == 1) {
                  String owner = owners.iterator().next();
                  if (!own.map(owner::equals).orElse(false)) {
                    violations.add(
                        entity.getName()
                            + " is held by the aggregate root in "
                            + owner
                            + " but sits in "
                            + entity.getPackageName());
                  }
                } else if (cut.aggregatePackage(entity).isEmpty()) {
                  violations.add(
                      entity.getName()
                          + " is held by no aggregate root and sits in "
                          + entity.getPackageName()
                          + ", which holds no aggregate root");
                }
              }
              fail(
                  "Every entity must live in the aggregate package of the root that holds it.",
                  violations.stream().sorted().toList());
            })
        .experimental()
        .selecting(
            "Non-interface classes assignable to the entity role but not to the aggregate-root"
                + " role that the layout places in a domain model.")
        .checking(
            "The owning root of an entity is the aggregate root whose instance state holds it -"
                + " through a field's type, arrays or generic arguments, directly or through"
                + " other entities it holds. An entity held by roots of one aggregate package"
                + " sits in that package or below it; an entity held by roots of two or more"
                + " aggregate packages is reported; an entity no root holds sits in an aggregate"
                + " package - a sub-package of the model package that holds an aggregate root."
                + " Roots that sit directly in the model package hold nothing for this rule. An"
                + " empty selection passes.",
            "move the entity into the package of the aggregate root that holds it; an entity two"
                + " aggregates need is a sign of a missing aggregate or of a value");
  }

  public static DcaRule aggregatePackagesDoNotUseEachOther() {
    return DcaRule.check(
            "DCA-TAC-030",
            "A type in one aggregate package is not used by another aggregate package",
            "What one aggregate owns, another does not touch: the other aggregate is referenced"
                + " by an identity, and an identity or a value two aggregates need belongs to both"
                + " - it lives in the model package above them, the lowest common package. Domain"
                + " services, read models, the application and the adapters span"
                + " aggregates and may use any of them",
            arch -> {
              ModelPackages cut = new ModelPackages(arch);
              java.util.Set<String> violations = new java.util.TreeSet<>();
              for (JavaClass type :
                  classesMatching(arch, c -> cut.aggregatePackage(c).isPresent())) {
                String from = cut.aggregatePackage(type).orElseThrow();
                type.getDirectDependenciesFromSelf().stream()
                    .forEach(
                        dependency -> {
                          JavaClass target = dependency.getTargetClass().getBaseComponentType();
                          cut.aggregatePackage(target)
                              .filter(to -> !to.equals(from))
                              .ifPresent(
                                  to ->
                                      violations.add(
                                          type.getName()
                                              + " in "
                                              + from
                                              + " uses "
                                              + target.getName()
                                              + " of the aggregate package "
                                              + to));
                        });
              }
              fail(
                  "An aggregate package must not use a type of another aggregate package; move a"
                      + " type two aggregates need into the model package.",
                  List.copyOf(violations));
            })
        .experimental()
        .selecting(
            "Classes in an aggregate package: a sub-package directly below the model package of a"
                + " domain layer, at any depth, that holds a concrete class assignable to the"
                + " aggregate-root role.")
        .checking(
            "No selected class depends - by field, method signature, call, constructor,"
                + " inheritance, annotation or any other dependency the class file records - on a"
                + " class of another aggregate package of the same model package; arrays count by"
                + " their component type. Dependencies on the model package itself, on concept"
                + " modules (sub-packages without an aggregate root) and on everything outside the"
                + " model package pass. An empty selection passes.",
            "move the type both aggregates need - an identity, a value - into the model package,"
                + " and reference the other aggregate by its identity only");
  }

  public static DcaRule modelPackageDependsOnNoSubPackage() {
    return DcaRule.check(
            "DCA-TAC-031",
            "The model package itself depends on no aggregate or concept sub-package",
            "The model package holds what several aggregates share; the sub-packages build on it."
                + " A shared type that reaches down into one aggregate or concept module is not"
                + " shared - it belongs to that package - and the dependency runs in a circle"
                + " through the model",
            arch -> {
              ModelPackages cut = new ModelPackages(arch);
              java.util.Set<String> violations = new java.util.TreeSet<>();
              for (JavaClass type : classesMatching(arch, cut::inModelPackageItself)) {
                type.getDirectDependenciesFromSelf()
                    .forEach(
                        dependency -> {
                          JavaClass target = dependency.getTargetClass().getBaseComponentType();
                          cut.subPackage(target)
                              .filter(
                                  sub ->
                                      cut.modelPackage(type)
                                          .map(m -> sub.startsWith(m + "."))
                                          .orElse(false))
                              .ifPresent(
                                  sub ->
                                      violations.add(
                                          type.getName()
                                              + " uses "
                                              + target.getName()
                                              + " of the sub-package "
                                              + sub));
                        });
              }
              fail(
                  "The model package must not depend on its sub-packages; move the type into the"
                      + " sub-package it serves or the shared type up into the model package.",
                  List.copyOf(violations));
            })
        .experimental()
        .selecting(
            "Classes that sit directly in the model package of a domain layer - not in a"
                + " sub-package of it.")
        .checking(
            "No selected class depends - by any dependency the class file records, arrays by"
                + " their component type - on a class in a sub-package of its own model package,"
                + " whether that sub-package holds an aggregate root or not. An empty selection"
                + " passes.",
            "move the type into the sub-package it serves, or move the type it uses up into the"
                + " model package");
  }

  /**
   * The aggregate packages of the model package {@code model} whose aggregate roots appear among
   * {@code types}.
   */
  private static java.util.Set<String> aggregatePackagesOf(
      ModelPackages cut, String model, java.util.Collection<JavaClass> types, DcaMarkers markers) {
    java.util.Set<String> packages = new java.util.TreeSet<>();
    for (JavaClass t : types) {
      if (ModelPackages.isAggregateRoot(t, markers)) {
        cut.aggregatePackage(t).filter(p -> p.startsWith(model + ".")).ifPresent(packages::add);
      }
    }
    return packages;
  }

  public static DcaRule domainEventsLiveWithTheAggregateThatRaisesThem() {
    return DcaRule.check(
            "DCA-TAC-032",
            "A domain event lives in the package of the aggregate that raises it",
            "The aggregate whose state change the event records owns it; the event sits beside the"
                + " root that raises it, so the aggregate package shows what the aggregate does and"
                + " what it announces. An event raised by two aggregates is two facts under one name",
            arch -> {
              ModelPackages cut = new ModelPackages(arch);
              DcaMarkers markers = arch.layout().markers();
              List<String> violations = new ArrayList<>();
              for (JavaClass event :
                  classesMatching(
                      arch,
                      c ->
                          markers.is("domainEvent").test(c)
                              && !c.isInterface()
                              && !c.getModifiers().contains(JavaModifier.ABSTRACT)
                              && cut.modelPackageOfLayer(c).isPresent())) {
                String model = cut.modelPackageOfLayer(event).orElseThrow();
                java.util.Set<String> raisers = new java.util.TreeSet<>();
                java.util.stream.Stream.concat(
                        event.getConstructorCallsToSelf().stream().map(c -> c.getOriginOwner()),
                        event.getMethodCallsToSelf().stream()
                            .filter(
                                c ->
                                    c.getTarget()
                                        .resolveMember()
                                        .map(
                                            m ->
                                                m.getModifiers().contains(JavaModifier.STATIC)
                                                    && m.getRawReturnType().equals(event))
                                        .orElse(false))
                            .map(c -> c.getOriginOwner()))
                    .filter(origin -> !origin.equals(event))
                    .forEach(
                        origin ->
                            cut.aggregatePackage(origin)
                                .filter(p -> p.startsWith(model + "."))
                                .ifPresent(raisers::add));
                if (raisers.size() > 1) {
                  violations.add(
                      event.getName()
                          + " is raised by the aggregates of several packages: "
                          + String.join(", ", raisers));
                } else if (raisers.size() == 1) {
                  String raiser = raisers.iterator().next();
                  if (!ModelPackages.sitsIn(event, raiser)) {
                    violations.add(
                        event.getName()
                            + " is raised by the aggregate in "
                            + raiser
                            + " but sits in "
                            + event.getPackageName());
                  }
                }
              }
              fail(
                  "Every domain event must live in the package of the aggregate that raises it.",
                  violations.stream().sorted().toList());
            })
        .experimental()
        .selecting(
            "Concrete classes assignable to the domain-event role that the layout places in a"
                + " domain layer, wherever in that layer they sit.")
        .checking(
            "An aggregate package raises an event when one of its classes - nested classes"
                + " included - calls a constructor of the event or a static method of the event"
                + " that returns it; calls inside the event itself do"
                + " not count, and only aggregate packages of the event's own model package count."
                + " Raised by one aggregate package, the event sits in it or below it; raised by"
                + " two or more, it is reported; raised by none - built only by a domain service,"
                + " say - it is not checked. An empty selection passes.",
            "move the event into the package of the aggregate that raises it; an event two"
                + " aggregates raise is two events");
  }

  public static DcaRule specificationsLiveWithTheirAggregate() {
    return DcaRule.check(
            "DCA-TAC-033",
            "A specification over one aggregate lives in that aggregate's package",
            "A specification is a rule about one aggregate's state; it belongs to that aggregate as"
                + " much as its invariants do. A specification over two aggregates takes both and is"
                + " a domain service",
            arch -> {
              ModelPackages cut = new ModelPackages(arch);
              DcaMarkers markers = arch.layout().markers();
              DescribedPredicate<JavaClass> isSpecification =
                  AdvancedPatternRules.specifications(markers, arch.layout().specificationSuffix());
              List<String> violations = new ArrayList<>();
              for (JavaClass spec :
                  classesMatching(
                      arch,
                      c -> isSpecification.test(c) && cut.modelPackageOfLayer(c).isPresent())) {
                java.util.Set<JavaClass> subjects = new java.util.LinkedHashSet<>();
                for (JavaMethod method : spec.getMethods()) {
                  if (method.getModifiers().contains(JavaModifier.SYNTHETIC)
                      || method.getModifiers().contains(JavaModifier.BRIDGE)) {
                    continue;
                  }
                  method
                      .getParameterTypes()
                      .forEach(t -> subjects.addAll(TypeInspection.involvedTypes(t)));
                }
                spec.getInterfaces().forEach(t -> subjects.addAll(TypeInspection.involvedTypes(t)));
                spec.getSuperclass()
                    .ifPresent(t -> subjects.addAll(TypeInspection.involvedTypes(t)));
                placeWithTheOneAggregate(
                    cut, markers, spec, subjects, "is a specification over", violations);
              }
              fail(
                  "Every specification over one aggregate must live in that aggregate's package.",
                  violations.stream().sorted().toList());
            })
        .experimental()
        .selecting(
            "Non-interface classes assignable to the specification role or named *Specification"
                + " (the selection of DCA-ADV-017) that the layout places in a domain layer.")
        .checking(
            "The specification is over the aggregate roots that appear in the parameter types of"
                + " the methods it declares or in the type arguments of the types it extends or"
                + " implements, at any generic depth. Over the roots of exactly one aggregate"
                + " package of its own model package, it sits in that package or below it; over"
                + " two or more, or over none, it is not checked. An empty selection passes.",
            "move the specification into the package of the aggregate it tests");
  }

  public static DcaRule factoriesLiveWithTheirAggregate() {
    return DcaRule.check(
            "DCA-TAC-034",
            "A factory of an aggregate lives in that aggregate's package",
            "A factory builds one aggregate whole and valid; it knows the aggregate's inside and"
                + " changes with it. A factory that builds from several aggregates is a domain"
                + " service",
            arch -> {
              ModelPackages cut = new ModelPackages(arch);
              DcaMarkers markers = arch.layout().markers();
              List<String> violations = new ArrayList<>();
              for (JavaClass factory :
                  classesMatching(
                      arch,
                      c ->
                          markers.is("factory").test(c)
                              && !c.isInterface()
                              && cut.modelPackageOfLayer(c).isPresent())) {
                java.util.Set<JavaClass> built = new java.util.LinkedHashSet<>();
                for (JavaMethod method : factory.getMethods()) {
                  if (method.getModifiers().contains(JavaModifier.SYNTHETIC)
                      || method.getModifiers().contains(JavaModifier.BRIDGE)) {
                    continue;
                  }
                  built.addAll(TypeInspection.involvedTypes(method.getReturnType()));
                }
                placeWithTheOneAggregate(cut, markers, factory, built, "builds", violations);
              }
              fail(
                  "Every factory of an aggregate must live in that aggregate's package.",
                  violations.stream().sorted().toList());
            })
        .experimental()
        .selecting(
            "Non-interface classes assignable to the factory role that the layout places in a"
                + " domain layer.")
        .checking(
            "The factory builds the aggregate roots that appear in the return types of the methods"
                + " it declares - the type itself or a generic argument at any depth. Building the"
                + " roots of exactly one aggregate package of its own model package, it sits in"
                + " that package or below it; building two or more, or none, it is not checked. An"
                + " empty selection passes.",
            "move the factory into the package of the aggregate it builds");
  }

  /**
   * DCA-TAC-035. An aggregate root is saved or returned whole by exactly one output port - its
   * repository. Ids and values of the root may appear in any port.
   */
  public DcaRule aggregateRootsAreCarriedByTheirRepositoryOnly() {
    return DcaRule.check(
            "DCA-TAC-035",
            "An aggregate root is taken or returned whole by its repository only",
            "The repository is the one way an aggregate enters and leaves the store, so its"
                + " invariants hold across one transaction boundary. A second port that takes or"
                + " returns the root whole - another repository, a store, a gateway - is a second"
                + " writer or reader of the same consistency boundary: the two drift apart and the"
                + " aggregate is persisted twice. Other ports carry the root's id or the values"
                + " they need",
            arch -> {
              DcaMarkers markers = arch.layout().markers();
              DescribedPredicate<JavaClass> outputPort = markers.is("outputPort");
              DescribedPredicate<JavaClass> repository = markers.is("repository");
              java.util.Map<String, java.util.Set<String>> portsOf = new java.util.TreeMap<>();
              java.util.Set<String> repositories = new java.util.HashSet<>();
              arch.classes().stream()
                  .filter(c -> c.isInterface() && outputPort.test(c))
                  .forEach(
                      port -> {
                        if (repository.test(port)) {
                          repositories.add(port.getName());
                        }
                        HexagonalRules.involvedBySignature(port).values().stream()
                            .flatMap(java.util.Set::stream)
                            .filter(c -> !c.isInterface() && isConcreteAggregateRoot(c, markers))
                            .forEach(
                                root ->
                                    portsOf
                                        .computeIfAbsent(
                                            root.getName(), k -> new java.util.TreeSet<>())
                                        .add(port.getName()));
                      });
              List<String> violations = new ArrayList<>();
              portsOf.forEach(
                  (root, ports) -> {
                    if (ports.size() > 1) {
                      violations.add(
                          root
                              + " is taken or returned by "
                              + ports.size()
                              + " output ports: "
                              + String.join(", ", ports));
                    } else if (!repositories.contains(ports.iterator().next())) {
                      violations.add(
                          root
                              + " is taken or returned by "
                              + ports.iterator().next()
                              + ", which is no repository");
                    }
                  });
              fail(
                  "An aggregate root must be taken or returned whole by its repository only.",
                  violations);
            })
        .experimental()
        .selecting(
            "Every interface anywhere under scan assignable to the output-port role - repositories,"
                + " stores, gateways and every other output port alike - with its methods,"
                + " inherited ones included, the type arguments it gives its supertypes resolved;"
                + " static methods are not selected.")
        .checking(
            "For each concrete class assignable to the aggregate-root role, the output ports whose"
                + " method parameter types or return types name it - the type itself, an array of"
                + " it or a generic argument at any depth, so Optional and List count - are at"
                + " most one, and that one is assignable to the repository role. The root's id,"
                + " its values and read models are other types and pass in any port. The message"
                + " names the root and every port that carries it. An empty selection passes.",
            "keep the root in its repository; give the other port the root's id or the values it"
                + " needs");
  }

  private static void placeWithTheOneAggregate(
      ModelPackages cut,
      DcaMarkers markers,
      JavaClass type,
      java.util.Collection<JavaClass> subjects,
      String verb,
      List<String> violations) {
    String model = cut.modelPackageOfLayer(type).orElseThrow();
    java.util.Set<String> packages = aggregatePackagesOf(cut, model, subjects, markers);
    if (packages.size() == 1) {
      String owner = packages.iterator().next();
      if (!ModelPackages.sitsIn(type, owner)) {
        violations.add(
            type.getName()
                + " "
                + verb
                + " the aggregate in "
                + owner
                + " but sits in "
                + type.getPackageName());
      }
    }
  }

  private static List<JavaClass> ownedAggregateRoots(DcaArchitecture arch) {
    DcaMarkers markers = arch.layout().markers();
    return classesMatching(
        arch,
        c ->
            markers.is("owned").test(c)
                && markers.is("aggregateRoot").test(c)
                && !c.isInterface()
                && !c.getModifiers().contains(JavaModifier.ABSTRACT));
  }

  /** The repository interfaces that bind the aggregate, by type argument or, raw, by name. */
  private static List<JavaClass> repositoriesOf(
      JavaClass aggregate, List<JavaClass> repositories, DcaArchitecture arch) {
    String markerName = arch.layout().markers().repository();
    List<JavaClass> bound = new ArrayList<>();
    for (JavaClass repository : repositories) {
      Optional<JavaType> argument = boundAggregateArgument(repository, markerName);
      if (argument.isPresent()) {
        if (!(argument.get() instanceof JavaTypeVariable)
            && argument.get().toErasure().equals(aggregate)) {
          bound.add(repository);
        }
      } else if (repository
              .getSimpleName()
              .equals(aggregate.getSimpleName() + arch.layout().repositorySuffix())
          && Objects.equals(
              arch.rootContextPackage(repository.getPackageName()),
              arch.rootContextPackage(aggregate.getPackageName()))) {
        bound.add(repository);
      }
    }
    return bound;
  }

  /**
   * The aggregate's id type: the second argument of the repository's binding, else the return type
   * of the aggregate's own id().
   */
  private static Optional<JavaClass> aggregateIdOf(
      JavaClass aggregate, JavaClass repository, DcaMarkers markers) {
    Optional<JavaType> bound = TypeInspection.typeArgument(repository, markers.repository(), 1);
    if (bound.isPresent() && !(bound.get() instanceof JavaTypeVariable)) {
      return Optional.of(bound.get().toErasure());
    }
    return aggregate.getAllMethods().stream()
        .filter(m -> m.getName().equals("id") && m.getRawParameterTypes().isEmpty())
        .map(JavaMethod::getRawReturnType)
        .filter(type -> markers.is("id").test(type))
        .filter(type -> !type.getName().equals(markers.id()))
        .findFirst();
  }

  private static boolean isScopedLookup(
      JavaMethod method,
      JavaClass aggregate,
      JavaClass aggregateId,
      JavaClass ownerId,
      DcaMarkers markers) {
    if (!TypeInspection.involvedTypes(method.getReturnType()).contains(aggregate)) {
      return false;
    }
    List<JavaClass> parameters = new ArrayList<>(method.getRawParameterTypes());
    if (!parameters.remove(ownerId)) {
      return false;
    }
    return parameters.stream()
        .anyMatch(
            type -> aggregateId != null ? type.equals(aggregateId) : markers.is("id").test(type));
  }

  /**
   * The factory that rebuilds a stored object: static, returning the type that declares it, named
   * as the layout configures ({@code reconstitute}, {@code restore} by default), case ignored.
   */
  private static boolean isReconstitutingFactory(
      JavaClass type, JavaMethod method, Set<String> names) {
    return method.getModifiers().contains(JavaModifier.STATIC)
        && method.getRawReturnType().equals(type)
        && names.contains(method.getName().toLowerCase(java.util.Locale.ROOT));
  }

  /** The pairs of constant names that say yes and no, normalised: lower case, no underscores. */
  private static final List<Set<String>> NEGATION_PAIRS =
      List.of(
          Set.of("yes", "no"),
          Set.of("true", "false"),
          Set.of("on", "off"),
          Set.of("present", "absent"),
          Set.of("enabled", "disabled"));

  /** The prefixes that negate a constant's name: NOT_X, NO_X, NON_X, UN_X and UNX. */
  private static final List<String> NEGATING_PREFIXES = List.of("not", "no", "non", "un");

  /**
   * The finding for an enum of exactly two constants that name one fact and its negation - a
   * boolean in disguise - or {@code null}.
   */
  private static String booleanInDisguise(JavaClass type) {
    if (!type.isEnum() || type.getEnumConstants().size() != 2) {
      return null;
    }
    List<String> names =
        type.getEnumConstants().stream().map(constant -> constant.name()).sorted().toList();
    String first = normalisedConstant(names.get(0));
    String second = normalisedConstant(names.get(1));
    boolean pair =
        NEGATION_PAIRS.contains(Set.of(first, second))
            || negates(first, second)
            || negates(second, first);
    return pair
        ? "enum with the constants "
            + names.get(0)
            + " and "
            + names.get(1)
            + " names one fact and its negation - a boolean in disguise"
        : null;
  }

  private static String normalisedConstant(String name) {
    return name.replace("_", "").toLowerCase(java.util.Locale.ROOT);
  }

  private static boolean negates(String negated, String fact) {
    return !fact.isEmpty()
        && NEGATING_PREFIXES.stream().anyMatch(prefix -> negated.equals(prefix + fact));
  }

  /** A boolean or its box: a yes/no fact as a field, a predicate as a return type. */
  private static boolean isBoolean(JavaClass type) {
    return type.getName().equals("boolean") || type.getName().equals("java.lang.Boolean");
  }

  /** A value or an identifier of exactly one instance field: it wraps that field's primitive. */
  private static boolean isWrapperValue(JavaClass type, DcaMarkers markers) {
    if (!markers.is("value").test(type) && !markers.is("id").test(type)) {
      return false;
    }
    return instanceFieldCount(type) == 1;
  }

  private static long instanceFieldCount(JavaClass type) {
    return type.getFields().stream()
        .filter(
            f ->
                !f.getModifiers().contains(JavaModifier.STATIC)
                    && !f.getModifiers().contains(JavaModifier.SYNTHETIC))
        .count();
  }

  /** A failure reports what was refused - the raw input included - and is no value itself. */
  private static boolean isFailure(JavaClass type, DcaMarkers markers) {
    return markers.is("domainException").test(type) || markers.is("portException").test(type);
  }

  /**
   * A type declared inside a value or an id - the value's own error shapes, which carry the input
   * it refused. "With everything it declares" holds for its nested types too.
   */
  private static boolean nestedInWrapperOrValue(JavaClass type, DcaMarkers markers) {
    for (java.util.Optional<JavaClass> enclosing = type.getEnclosingClass();
        enclosing.isPresent();
        enclosing = enclosing.get().getEnclosingClass()) {
      if (markers.is("value").test(enclosing.get()) || markers.is("id").test(enclosing.get())) {
        return true;
      }
    }
    return false;
  }

  /** The type names of every building block the layout names. */
  private static Set<String> buildingBlockTypes(DcaMarkers markers) {
    return Set.of(
        markers.aggregateRoot(),
        markers.entity(),
        markers.value(),
        markers.id(),
        markers.domainEvent(),
        markers.integrationEvent(),
        markers.domainService(),
        markers.factory(),
        markers.specification(),
        markers.domainException(),
        markers.outputPort(),
        markers.repository(),
        markers.store());
  }

  /** Whether a building block the type implements declares a method of this name and arity. */
  private static boolean implementsBuildingBlock(
      JavaClass type, JavaMethod method, Set<String> buildingBlocks) {
    List<JavaClass> supertypes = new ArrayList<>(type.getAllRawInterfaces());
    supertypes.addAll(type.getAllRawSuperclasses());
    return supertypes.stream()
        .filter(s -> buildingBlocks.contains(s.getName()))
        .flatMap(s -> s.getMethods().stream())
        .anyMatch(
            m ->
                m.getName().equals(method.getName())
                    && m.getRawParameterTypes().size() == method.getRawParameterTypes().size());
  }

  /** The {@code values()} and {@code valueOf(String)} the language declares on every enum. */
  private static boolean isEnumImplicit(JavaClass type, JavaMethod method) {
    return type.isEnum()
        && (isEnumValueOf(type, method)
            || (method.getName().equals("values") && method.getRawParameterTypes().isEmpty()));
  }

  /** The bare types a declared type involves, generic arguments included; "" when none. */
  private static String bareTypesIn(JavaType type) {
    return type.getAllInvolvedRawTypes().stream()
        .map(JavaClass::getName)
        .filter(BARE_TYPES::contains)
        .map(name -> name.substring(name.lastIndexOf('.') + 1))
        .distinct()
        .sorted()
        .collect(Collectors.joining(", "));
  }

  // ---------------------------------------------------------------------------------------------
  // Helpers
  // ---------------------------------------------------------------------------------------------

  /**
   * The {@code valueOf(String)} the language declares on every enum - not a factory of the model.
   */
  private static boolean isEnumValueOf(JavaClass type, JavaMethod method) {
    return type.isEnum()
        && method.getName().equals("valueOf")
        && method.getRawParameterTypes().size() == 1
        && method.getRawParameterTypes().get(0).getName().equals("java.lang.String");
  }

  private static List<JavaClass> concreteClassesAssignableTo(
      DcaArchitecture arch, DescribedPredicate<JavaClass> role) {
    return classesMatching(arch, c -> role.test(c) && !c.isInterface());
  }

  private static List<JavaClass> aggregateRootClasses(DcaArchitecture arch) {
    return classesMatching(
        arch,
        c ->
            arch.layout().markers().is("aggregateRoot").test(c)
                && !c.isInterface()
                && !c.getModifiers().contains(JavaModifier.ABSTRACT)
                && !c.isRecord());
  }

  private static List<JavaClass> nonRootEntities(DcaArchitecture arch) {
    return classesMatching(
        arch,
        c ->
            arch.layout().markers().is("entity").test(c)
                && !arch.layout().markers().is("aggregateRoot").test(c)
                && !c.isInterface());
  }

  /**
   * The aggregate type a repository interface binds: the first type argument of the parameterised
   * repository marker it extends, or of an intermediate port that is itself assignable to the
   * marker. Empty when the marker is not generic, when it is used raw, or when the binding only
   * becomes concrete further up a chain that substitutes type parameters - the rule then falls back
   * to resolving the aggregate by name.
   */
  private static Optional<JavaType> boundAggregateArgument(JavaClass type, String markerName) {
    for (JavaType candidate : type.getInterfaces()) {
      JavaClass erasure = candidate.toErasure();
      boolean isMarker = erasure.getName().equals(markerName) || erasure.isAssignableTo(markerName);
      if (isMarker
          && candidate instanceof JavaParameterizedType parameterized
          && !parameterized.getActualTypeArguments().isEmpty()) {
        return Optional.of(parameterized.getActualTypeArguments().get(0));
      }
    }
    return Optional.empty();
  }

  private static List<JavaClass> repositoryInterfaces(DcaArchitecture arch) {
    return classesMatching(
        arch,
        c ->
            arch.layout().markers().is("repository").test(c)
                && c.isInterface()
                && !c.getSimpleName().equals(arch.layout().repositorySuffix()));
  }

  private static List<JavaClass> storeInterfaces(DcaArchitecture arch) {
    return classesMatching(
        arch,
        c ->
            arch.layout().markers().is("store").test(c)
                && c.isInterface()
                && !c.getSimpleName().equals(arch.layout().storeSuffix()));
  }

  /** The simple name of a configured marker, for a message a reader has to recognise. */
  private static String simpleName(String fqn) {
    return fqn.substring(fqn.lastIndexOf('.') + 1);
  }

  private static List<JavaClass> classesMatching(
      DcaArchitecture arch, Predicate<JavaClass> filter) {
    return arch.classes().stream().filter(filter).collect(Collectors.toList());
  }

  private static boolean isConcreteAggregateRoot(JavaClass type, DcaMarkers markers) {
    return markers.is("aggregateRoot").test(type);
  }

  private static boolean isConcreteNonRootEntity(JavaClass type, DcaMarkers markers) {
    return markers.is("entity").test(type) && !markers.is("aggregateRoot").test(type);
  }

  private static boolean isSetter(JavaMethod method) {
    String name = method.getName();
    return name.startsWith("set")
        && name.length() > 3
        && Character.isUpperCase(name.charAt(3))
        && method.getRawParameterTypes().size() == 1
        && method.getRawReturnType().getName().equals("void");
  }

  /**
   * {@code Owner has field 'f' of type X} when the field's own type is the offender, {@code Owner
   * has field 'f' containing X} when it is hidden in a container or type argument.
   */
  private static String fieldDescription(JavaClass owner, JavaField field, JavaClass involved) {
    String relation = involved.equals(field.getRawType()) ? "' of type " : "' containing ";
    return owner.getName() + " has field '" + field.getName() + relation + involved.getName();
  }

  private static void fail(String message, List<String> violations) {
    if (!violations.isEmpty()) {
      throw new DcaRuleViolation(message, violations);
    }
  }
}
