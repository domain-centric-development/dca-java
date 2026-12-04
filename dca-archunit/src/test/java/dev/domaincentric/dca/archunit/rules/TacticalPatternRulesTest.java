package dev.domaincentric.dca.archunit.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import dev.domaincentric.dca.archunit.DcaArchitecture;
import dev.domaincentric.dca.archunit.DcaLayout;
import dev.domaincentric.dca.archunit.DcaRuleViolation;
import dev.domaincentric.dca.archunit.DcaRules;
import dev.domaincentric.dca.archunit.Fixtures;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class TacticalPatternRulesTest {

  private static final String GOOD = Fixtures.ROOT + ".tactical.good";
  private static final String BAD = Fixtures.ROOT + ".tactical.bad";
  private static final String STATICS = Fixtures.ROOT + ".tactical.statics";

  @Test
  void ruleSetHasStableShape() {
    TacticalPatternRules set = new TacticalPatternRules(DcaLayout.forBasePackage(GOOD));
    assertEquals("tactical", set.name());
    assertEquals(34, set.rules().size());
    Fixtures.assertIdsAreSequential(set, "TAC");
  }

  @TestFactory
  Stream<DynamicTest> goodFixturePasses() {
    return Fixtures.goodFixturePasses(
        TacticalPatternRules::new,
        GOOD,
        // experimental and stricter than this fixture; its positive fixture is .tactical.primitives
        "DCA-TAC-025",
        // positive fixture in .tactical.ownership
        "DCA-TAC-026",
        // experimental; the shared fixture keeps a flat model, positive fixture in
        // .tactical.modelcut
        "DCA-TAC-028",
        "DCA-TAC-029",
        "DCA-TAC-030",
        "DCA-TAC-031",
        // experimental; fixtures in .tactical.modelplacement
        "DCA-TAC-032",
        "DCA-TAC-033",
        "DCA-TAC-034",
        // experimental; fixtures in .tactical.rootports
        "DCA-TAC-035");
  }

  /** Every tactical rule has a negative fixture. */
  @TestFactory
  Stream<DynamicTest> badFixtureFails() {
    return Fixtures.badFixtureFails(
        TacticalPatternRules::new,
        BAD,
        // negative fixture in .tactical.factories
        "DCA-TAC-024",
        // negative fixture in .tactical.primitives
        "DCA-TAC-025",
        // negative fixture in .tactical.ownership
        "DCA-TAC-026",
        // negative fixture in .tactical.gateways
        "DCA-TAC-027",
        // negative fixtures in .tactical.modelcut
        "DCA-TAC-028",
        "DCA-TAC-029",
        "DCA-TAC-030",
        "DCA-TAC-031",
        // experimental; fixtures in .tactical.modelplacement
        "DCA-TAC-032",
        "DCA-TAC-033",
        "DCA-TAC-034",
        // experimental; fixtures in .tactical.rootports
        "DCA-TAC-035");
  }

  @Test
  @DisplayName(
      "a static port breaks persistence ignorance (TAC-002), a static same-type field holds no aggregate (TAC-003)")
  void staticFieldsArePortsButNotAggregateState() {
    String message = Fixtures.violation(STATICS, "DCA-TAC-002").getMessage();
    assertTrue(message.contains("lookup"), message);
    Fixtures.rule(STATICS, "DCA-TAC-003").check(Fixtures.arch(STATICS));
  }

  @Test
  void markerInterfacesAndSuppliersCannotHideIdentities() {
    assertReported(
        Fixtures.violation(BAD, "DCA-TAC-003").violations(),
        ".Order",
        "linkedOrder",
        "OrderReference");
    assertReported(
        Fixtures.violation(BAD, "DCA-TAC-003").violations(), ".Order", "suppliedOrder", "Order");
    assertReported(
        Fixtures.violation(BAD, "DCA-TAC-007").violations(),
        ".Shipment",
        "linkedOrder",
        "OrderReference");
    assertReported(
        Fixtures.violation(BAD, "DCA-TAC-008").violations(),
        ".ReferenceValue",
        "order",
        "OrderReference");
  }

  private static void assertReported(List<String> violations, String owner, String... fragments) {
    assertTrue(
        violations.stream()
            .anyMatch(v -> v.contains(owner) && Stream.of(fragments).allMatch(f -> v.contains(f))),
        "expected a violation for "
            + owner
            + " mentioning "
            + List.of(fragments)
            + " in:\n"
            + String.join("\n", violations));
  }

  /**
   * A field's type is walked completely — map values, optionals, arrays and nested containers — not
   * only the first type argument of a {@code List}, {@code Set} or {@code Collection}.
   */
  @Test
  @DisplayName("DCA-TAC-008 finds identities in a map, an optional and a nested container")
  void valueObjectHidingIdentitiesInContainersIsReported() {
    List<String> violations = Fixtures.violation(BAD, "DCA-TAC-008").violations();
    assertReported(violations, "Ledger", "ordersBySku", "Order", "aggregate root");
    assertReported(violations, "Ledger", "lastShipment", "Shipment", "entity");
    assertReported(violations, "Ledger", "customers", "Customer", "aggregate root");
  }

  @Test
  @DisplayName("DCA-TAC-003 finds another aggregate root inside a nested container")
  void aggregateHidingAnotherAggregateInNestedContainerIsReported() {
    List<String> violations = Fixtures.violation(BAD, "DCA-TAC-003").violations();
    assertReported(violations, ".Order", "customersByRegion", "Customer");
  }

  /**
   * A container of the aggregate's own type holds <em>other</em> instances of that aggregate.
   * Direct references and containers are both rejected.
   */
  @Test
  @DisplayName("DCA-TAC-003 rejects containers of the own aggregate type, rejects a direct field")
  void containersOfTheOwnAggregateTypeAreReported() {
    List<String> violations = Fixtures.violation(BAD, "DCA-TAC-003").violations();
    for (String container : List.of("children", "parent", "siblings", "byName", "tree")) {
      assertReported(violations, ".Category", "'" + container + "'", "containing", "Category");
    }
    assertReported(violations, ".Category", "'root'", "of type", "Category");
    assertReported(violations, ".Order", "'customer'", "of type", "Customer");
    // the good fixture's Category holds a CategoryId parent and List<CategoryId> - see
    // goodFixturePasses
  }

  @Test
  @DisplayName("DCA-TAC-007 finds aggregate roots in an array")
  void entityHoldingAnArrayOfAggregatesIsReported() {
    List<String> violations = Fixtures.violation(BAD, "DCA-TAC-007").violations();
    assertReported(violations, "Shipment", "recipients", "Customer");
  }

  /**
   * {@code equals(Weight)} overloads instead of overriding: the class still compares by identity
   * through {@code Object.equals(Object)}. Only the exact signatures count.
   */
  @Test
  @DisplayName("DCA-TAC-012 does not mistake an equals overload for an override")
  void equalsOverloadIsNotAttributeEquality() {
    DcaRuleViolation violation = Fixtures.violation(BAD, "DCA-TAC-012");
    assertTrue(
        violation.violations().stream().anyMatch(v -> v.contains("Weight")),
        violation.getMessage());
  }

  /**
   * An enum value object with constant-specific class bodies is compiled abstract, so requiring
   * {@code final} of it could never be satisfied. DCA-TAC-009 therefore does not select enums - as
   * the .NET twin never has.
   */
  @Test
  @DisplayName("DCA-TAC-009 does not select an enum value object")
  void enumValueObjectsAreNotSelected() {
    Fixtures.rule(GOOD, "DCA-TAC-009").check(Fixtures.arch(GOOD));
  }

  /** The asynchronous spellings are the same names to DCA-TAC-021, as they are in .NET. */
  @Test
  @DisplayName("DCA-TAC-021 reports the asynchronous write vocabulary too")
  void asynchronousRepositorySemanticsOnAStoreAreReported() {
    DcaRuleViolation violation = Fixtures.violation(BAD, "DCA-TAC-021");
    assertTrue(
        violation.violations().stream().anyMatch(v -> v.contains("saveAsync")),
        violation.getMessage());
  }

  /**
   * The aggregate comes from the bound type argument, and the name must name it. A repository bound
   * to one aggregate and named after another is what the name-only resolution could not see.
   */
  @Test
  @DisplayName("DCA-TAC-016 reports a repository named after another aggregate than it binds")
  void aRepositoryMustBeNamedAfterTheAggregateItBinds() {
    DcaRuleViolation violation = Fixtures.violation(BAD, "DCA-TAC-016");

    assertTrue(
        violation.violations().stream()
            .anyMatch(
                v -> v.contains("CategoryRepository") && v.contains("name it OrderRepository")),
        violation.getMessage());
  }

  /**
   * A generic intermediate port binds a type variable, not an aggregate. Resolving its name would
   * look for a class called "Audited" and report a violation with no remedy, so it is skipped.
   */
  @Test
  @DisplayName("DCA-TAC-016 skips a generic intermediate repository port")
  void aGenericIntermediateRepositoryPortIsSkipped() {
    Fixtures.rule(GOOD, "DCA-TAC-016").check(Fixtures.arch(GOOD));
  }

  /**
   * The suffix drives the selection, so a project whose ports are called something else configures
   * the layout rather than excluding the ids. With the repository suffix changed, the bad fixture's
   * {@code *Repository} interfaces are no longer selected and the two name-anchored rules pass.
   */
  @Test
  @DisplayName("the tactical suffixes select: a changed repository suffix moves the selection")
  void theRepositorySuffixDrivesTheSelection() {
    DcaLayout own = DcaLayout.forBasePackage(BAD).withRepositorySuffix("Gateway");
    DcaArchitecture arch = DcaArchitecture.of(own, new ClassFileImporter().importPackages(BAD));

    for (String id : java.util.List.of("DCA-TAC-013", "DCA-TAC-016")) {
      DcaRules.all(own).stream()
          .filter(r -> r.id().equals(id))
          .findFirst()
          .orElseThrow()
          .check(arch);
    }

    // and with the default suffix they still report, so the test is not vacuous
    assertTrue(
        Fixtures.violation(BAD, "DCA-TAC-016").violations().stream()
            .anyMatch(v -> v.contains("Repository")),
        "the default suffix still selects");
  }

  /** DCA-TAC-024: a neutral factory beside the stored one takes the same parameters. */
  @Test
  void twoFactoriesWithOneSignatureAreReported() {
    String message =
        Fixtures.violation(Fixtures.ROOT + ".tactical.factories.bad", "DCA-TAC-024").getMessage();

    assertTrue(message.contains("Password has 2 factories taking (java.lang.String)"), message);
    assertTrue(message.contains("fromHash, of"), message);
  }

  /**
   * One factory per origin, two named origins with equal parameters, and an enum's own factories
   * beside the language's valueOf.
   */
  @Test
  void oneFactoryPerOriginPasses() {
    Fixtures.passes(Fixtures.ROOT + ".tactical.factories.good", "DCA-TAC-024");
  }

  /**
   * DCA-TAC-025: a flag argument, a count, a moment, a list of strings and a value's bare
   * components; the boolean field behind a single yes/no fact passes.
   */
  @Test
  void barePrimitivesInTheDomainAreReported() {
    String message =
        Fixtures.violation(Fixtures.ROOT + ".tactical.primitives.bad", "DCA-TAC-025").getMessage();

    assertFalse(message.contains("field closed"), message);
    assertTrue(message.contains("markClosed(...) takes boolean as parameter 1"), message);
    assertTrue(message.contains("restore(...) takes int as parameter 3"), message);
    assertTrue(message.contains("restore(...) takes boolean as parameter 1"), message);
    assertFalse(message.contains("restore(...) takes boolean as parameter 2"), message);
    assertTrue(message.contains("field frozen is a public boolean anyone may set"), message);
    assertTrue(message.contains("field overdraftCount is int"), message);
    assertTrue(message.contains("field openedAt is Instant"), message);
    assertTrue(message.contains("field tags is String"), message);
    assertTrue(message.contains("field ownerId is UUID"), message);
    assertTrue(message.contains("rename(...) takes String"), message);
    assertFalse(message.contains("isClosed()"), message);
    assertTrue(message.contains("Address: field city is String; field street is String"), message);
    assertTrue(message.contains("AccountOpened: field holder is String"), message);
    assertFalse(message.contains("occurredOn"), message);
    assertFalse(message.contains("PostalCode"), message);
    assertFalse(message.contains("AccountId"), message);
    assertFalse(message.contains("toString"), message);
    assertTrue(
        message.contains(
            "Presence: enum with the constants ABSENT and PRESENT names one fact and its negation"),
        message);
  }

  /**
   * Values of values, an enum for a status, a boolean field told by freeze() and asked by
   * isFrozen(), and an event's occurredOn pass.
   */
  @Test
  void aDomainOfValueObjectsPasses() {
    // AccountStatus { OPEN, CLOSED } - two constants with names of their own - is no boolean
    Fixtures.passes(Fixtures.ROOT + ".tactical.primitives.good", "DCA-TAC-025");
  }

  /**
   * DCA-TAC-025 reads the reconstituting factory by the configured names: a project that names it
   * otherwise lists its own name, and the default reconstitute is then a flag argument again.
   */
  @Test
  void theReconstitutingFactoryFollowsTheConfiguredNames() {
    String pkg = Fixtures.ROOT + ".tactical.primitives.good";
    DcaLayout renamed = DcaLayout.forBasePackage(pkg).withReconstitutingFactories("rehydrate");

    AssertionError reported =
        assertThrows(
            AssertionError.class,
            () ->
                TacticalPatternRules.domainHoldsNoBarePrimitives()
                    .check(
                        DcaArchitecture.of(renamed, new ClassFileImporter().importPackages(pkg))));
    assertTrue(
        reported.getMessage().contains("reconstitute(...) takes boolean as parameter 4"),
        reported.getMessage());
  }

  /**
   * DCA-TAC-026: an owned aggregate whose repository loads it by id alone, and one that names no
   * owner id type.
   */
  @Test
  void anOwnedAggregateWithoutAScopedLookupIsReported() {
    String message =
        Fixtures.violation(Fixtures.ROOT + ".tactical.ownership.bad", "DCA-TAC-026").getMessage();

    assertTrue(
        message.contains(
            "MedicalRecordRepository declares no lookup taking RecordId and PatientId for the owned"
                + " aggregate"),
        message);
    assertTrue(message.contains("Consent is owned but names no owner id type"), message);
  }

  /**
   * A scoped lookup in either parameter order passes; an aggregate that is not owned needs none.
   */
  @Test
  void anOwnedAggregateWithAScopedLookupPasses() {
    Fixtures.passes(Fixtures.ROOT + ".tactical.ownership.good", "DCA-TAC-026");
  }

  /**
   * DCA-TAC-027: an aggregate and an entity that hold a domain gateway (the entity in a type
   * argument), a value that holds one in a static field read from a registry, a factory that looks
   * one up, a specification that builds an implementation and returns it.
   */
  @Test
  void aModelTypeThatHoldsOrObtainsADomainGatewayIsReported() {
    String message =
        Fixtures.violation(Fixtures.ROOT + ".tactical.gateways.bad", "DCA-TAC-027").getMessage();

    for (String offender :
        List.of(
            "Policy has field 'rates' of type",
            "Cover has field 'sources' containing",
            "Premium has field 'RATES' of type",
            "obtains a domain gateway from the field",
            "obtains a domain gateway from",
            "GatewayRegistry.riskRates()",
            "constructs the domain gateway",
            "InsurableRegion.rates() returns a domain gateway")) {
      assertTrue(message.contains(offender), offender + " in " + message);
    }
    assertFalse(message.contains("Policy.open"), "a parameter passes: " + message);
  }

  /**
   * An aggregate and a value that take the gateway as a parameter and call it, a domain service and
   * a use case that call it.
   */
  @Test
  void aGatewayReceivedAsAParameterPasses() {
    Fixtures.passes(Fixtures.ROOT + ".tactical.gateways.good", "DCA-TAC-027");
  }

  private static final String MODEL_CUT_GOOD = Fixtures.ROOT + ".tactical.modelcut.good";
  private static final String MODEL_CUT_BAD = Fixtures.ROOT + ".tactical.modelcut.bad";

  /**
   * A model cut into one package per aggregate, a shared identity in the model package and a
   * concept module both aggregates may use.
   */
  @TestFactory
  Stream<DynamicTest> aModelCutAlongAggregatesPasses() {
    return Stream.of("DCA-TAC-028", "DCA-TAC-029", "DCA-TAC-030", "DCA-TAC-031")
        .map(id -> DynamicTest.dynamicTest(id, () -> Fixtures.passes(MODEL_CUT_GOOD, id)));
  }

  /** DCA-TAC-028: a root loose in the model package, two roots in one aggregate package. */
  @Test
  void aRootWithoutAPackageOfItsOwnIsReported() {
    String message = Fixtures.violation(MODEL_CUT_BAD, "DCA-TAC-028").getMessage();
    assertTrue(message.contains("model.Fine sits directly in the model package"), message);
    assertTrue(message.contains("holds several aggregate roots"), message);
    assertTrue(message.contains("loan.Loan, ") && message.contains("loan.Reservation"), message);
    assertFalse(message.contains("member.Member"), message);
  }

  /**
   * DCA-TAC-029: an entity outside its root's package, one held by two aggregates, one held by no
   * root in a concept module.
   */
  @Test
  void anEntityOutsideItsAggregatePackageIsReported() {
    String message = Fixtures.violation(MODEL_CUT_BAD, "DCA-TAC-029").getMessage();
    assertTrue(message.contains("member.Renewal is held by the aggregate root in"), message);
    assertTrue(message.contains("loan.Penalty is held by the aggregates of several"), message);
    assertTrue(message.contains("period.Strike is held by no aggregate root"), message);
  }

  /** DCA-TAC-030: aggregates that use each other's identity, entity and value. */
  @Test
  void anAggregatePackageUsingAnotherIsReported() {
    String message = Fixtures.violation(MODEL_CUT_BAD, "DCA-TAC-030").getMessage();
    assertTrue(message.contains("member.Member in"), message);
    assertTrue(
        message.contains("uses " + MODEL_CUT_BAD + ".lending.domain.model.loan.LoanId"), message);
    assertTrue(message.contains("loan.Loan in"), message);
    assertTrue(message.contains("member.Renewal of the aggregate package"), message);
    assertFalse(
        message.contains("period."), "a concept module is no aggregate package: " + message);
  }

  /** DCA-TAC-031: a shared value that reaches down into an aggregate package. */
  @Test
  void theModelPackageReachingDownIsReported() {
    String message = Fixtures.violation(MODEL_CUT_BAD, "DCA-TAC-031").getMessage();
    assertTrue(message.contains("model.Shelf uses"), message);
    assertTrue(message.contains("member.MemberStatus of the sub-package"), message);
  }

  private static final String PLACEMENT_GOOD = Fixtures.ROOT + ".tactical.modelplacement.good";
  private static final String PLACEMENT_BAD = Fixtures.ROOT + ".tactical.modelplacement.bad";

  /**
   * An event, a specification and a factory beside the root they serve, and a specification over
   * two aggregates in a domain service, which is not checked.
   */
  @TestFactory
  Stream<DynamicTest> eventsSpecificationsAndFactoriesWithTheirAggregatePass() {
    return Stream.of(
            "DCA-TAC-028",
            "DCA-TAC-029",
            "DCA-TAC-030",
            "DCA-TAC-031",
            "DCA-TAC-032",
            "DCA-TAC-033",
            "DCA-TAC-034")
        .map(id -> DynamicTest.dynamicTest(id, () -> Fixtures.passes(PLACEMENT_GOOD, id)));
  }

  /** DCA-TAC-032: an event in a domain event package, an event two aggregates raise. */
  @Test
  void anEventAwayFromItsRaiserIsReported() {
    String message = Fixtures.violation(PLACEMENT_BAD, "DCA-TAC-032").getMessage();
    assertTrue(message.contains("event.LoanOpened is raised by the aggregate in"), message);
    assertTrue(message.contains("model.Noted is raised by the aggregates of several"), message);
  }

  /** DCA-TAC-033: a specification over one aggregate in another aggregate's package. */
  @Test
  void aSpecificationAwayFromItsAggregateIsReported() {
    String message = Fixtures.violation(PLACEMENT_BAD, "DCA-TAC-033").getMessage();
    assertTrue(
        message.contains("member.OverdueSpecification is a specification over the aggregate in"),
        message);
  }

  /** DCA-TAC-034: a factory of one aggregate loose in the model package. */
  @Test
  void aFactoryAwayFromItsAggregateIsReported() {
    String message = Fixtures.violation(PLACEMENT_BAD, "DCA-TAC-034").getMessage();
    assertTrue(message.contains("model.LoanFactory builds the aggregate in"), message);
  }

  private static final String ROOT_PORTS_GOOD = Fixtures.ROOT + ".tactical.rootports.good";
  private static final String ROOT_PORTS_BAD = Fixtures.ROOT + ".tactical.rootports.bad";

  /** DCA-TAC-035: a repository, a gateway taking the root's id, a read-model store. */
  @Test
  void theRepositoryAloneCarryingItsRootPasses() {
    Fixtures.passes(ROOT_PORTS_GOOD, "DCA-TAC-035");
  }

  /** DCA-TAC-035: two repositories for one root; a repository and a store saving one root. */
  @Test
  void aRootCarriedBySeveralPortsIsReported() {
    String message = Fixtures.violation(ROOT_PORTS_BAD, "DCA-TAC-035").getMessage();
    assertTrue(
        message.contains("loan.Loan is taken or returned by 2 output ports:")
            && message.contains("shared.LoanArchive")
            && message.contains("shared.LoanRepository"),
        message);
    assertTrue(
        message.contains("member.Member is taken or returned by 2 output ports:")
            && message.contains("shared.MemberSnapshotStore"),
        message);
  }
}
