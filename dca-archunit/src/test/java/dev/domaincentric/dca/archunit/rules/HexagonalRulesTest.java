package dev.domaincentric.dca.archunit.rules;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.domaincentric.dca.archunit.Fixtures;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/** Self-test of {@link HexagonalRules} against the shared hexagonal fixture tree. */
class HexagonalRulesTest {

  private static final String FIXTURES = Fixtures.ROOT + ".hexagonal";
  private static final String INFRASTRUCTURE = Fixtures.ROOT + ".infrastructure";

  @TestFactory
  Stream<DynamicTest> goodFixturePasses() {
    return Fixtures.goodFixturePasses(HexagonalRules::new, FIXTURES + ".good");
  }

  /** Every hexagonal rule has a negative fixture. */
  @TestFactory
  Stream<DynamicTest> badFixtureFails() {
    return Fixtures.badFixtureFails(
        HexagonalRules::new,
        FIXTURES + ".bad",
        // negative fixture in .hexagonal.getmapping
        "DCA-HEX-014",
        // informational diagnostic, never fails; observed in .hexagonal.enumnames
        "DCA-HEX-016",
        // negative fixture in .hexagonal.listeners
        "DCA-HEX-017",
        // negative fixture in .hexagonal.controllerplace
        "DCA-HEX-018",
        // negative fixture in .hexagonal.portplace
        "DCA-HEX-019",
        // informational diagnostic, never fails; observed in .hexagonal.authorization
        "DCA-HEX-020",
        // negative fixture in .hexagonal.godport
        "DCA-HEX-022",
        // negative fixture in .hexagonal.medium
        "DCA-HEX-023");
  }

  /**
   * The infrastructure predicate is exact: the root infrastructure package itself counts, and so
   * does a module's own {@code infrastructure} package — a class in either is an implementation
   * detail, wherever below the module it is imported from.
   */
  @Test
  @DisplayName("DCA-HEX-004 sees a class directly in the global infrastructure package")
  void incomingAdapterDependingOnRootInfrastructureIsReported() {
    String message = Fixtures.failure(INFRASTRUCTURE, "DCA-HEX-004").getMessage();
    assertTrue(message.contains("CartController") && message.contains("Wiring"), message);
  }

  @Test
  void outgoingAdapterMayReuseOwnAndGlobalInfrastructure() {
    Fixtures.rule(INFRASTRUCTURE, "DCA-HEX-005").check(Fixtures.arch(INFRASTRUCTURE));
  }

  @Test
  @DisplayName("DCA-HEX-005 names the foreign infrastructure client and survives unrelated ignores")
  void outgoingAdapterDependingOnForeignInfrastructureIsReportedByName() {
    String bad = FIXTURES + ".bad";
    var violation = Fixtures.violation(bad, "DCA-HEX-005");
    assertTrue(
        violation.violations().stream()
            .anyMatch(
                v ->
                    v.contains("ForeignInfrastructureAdapter")
                        && v.contains("infrastructure.Client")),
        violation.getMessage());
    // An ignore pattern that matches nothing must not swallow the first (or any) violation.
    var rule = Fixtures.rule(bad, "DCA-HEX-005");
    var selection =
        dev.domaincentric.dca.archunit.DcaRuleSelection.all()
            .ignoringViolationsMatching(rule.id(), ".*Unrelated.*");
    var outcome =
        dev.domaincentric.dca.archunit.DcaRuleExecution.execute(
            rule, Fixtures.arch(bad), selection);
    assertTrue(
        outcome.status() == dev.domaincentric.dca.archunit.DcaRuleOutcome.Status.FAILED
            && outcome.toString().contains("ForeignInfrastructureAdapter"),
        outcome.toString());
  }

  /** DCA-HEX-014, directly and through a helper the handler calls. */
  @Test
  void aGetHandlerThatDrivesACommandIsReported() {
    String message = Fixtures.failure(FIXTURES + ".getmapping.bad", "DCA-HEX-014").getMessage();

    assertTrue(
        message.contains(
            "LedgerController.show handles @GetMapping and drives a command through"
                + " PostEntryInputPort.execute"),
        message);
    assertTrue(message.contains("LedgerController.quickEntry handles @GetMapping"), message);
  }

  /** DCA-HEX-014 selects REST endpoint classes as well as server-rendering controllers. */
  @Test
  void aRestEndpointWhoseGetHandlerDrivesACommandIsReported() {
    String message = Fixtures.failure(FIXTURES + ".getmapping.bad", "DCA-HEX-014").getMessage();

    assertTrue(
        message.contains(
            "LedgerResource.quick handles @GetMapping and drives a command through"
                + " PostEntryInputPort.execute"),
        message);
  }

  /** DCA-HEX-014 reads the method attribute of a general mapping the preset names. */
  @Test
  void aGeneralMappingRestrictedToGetIsSelected() {
    String message = Fixtures.failure(FIXTURES + ".getmapping.bad", "DCA-HEX-014").getMessage();

    assertTrue(
        message.contains(
            "LedgerController.reverse handles @RequestMapping(method=GET) and drives a command"),
        message);
  }

  /**
   * DCA-HEX-014 selects a general mapping that names no method - it answers GET too - and reads the
   * method the same mapping names on the class.
   */
  @Test
  void aMappingThatNamesNoMethodIsAGetHandler() {
    String message = Fixtures.failure(FIXTURES + ".getmapping.bad", "DCA-HEX-014").getMessage();

    assertTrue(
        message.contains(
            "LedgerController.anyMethod handles @RequestMapping without method and drives a command"),
        message);
    assertTrue(
        message.contains("JournalController.undo handles @RequestMapping(method=GET) and drives"),
        message);
  }

  /** A GET handler that asks a query passes; a handler without the GET mapping is not selected. */
  @Test
  void aGetHandlerThatAsksAQueryPasses() {
    Fixtures.passes(FIXTURES + ".getmapping.good", "DCA-HEX-014");
  }

  /** DCA-HEX-017: synchronously, after the commit without a transaction, and through a helper. */
  @Test
  void aListenerThatDrivesAnInputPortInTheRaisingTransactionIsReported() {
    String message = Fixtures.failure(FIXTURES + ".listeners.bad", "DCA-HEX-017").getMessage();

    assertTrue(
        message.contains(
            "PostingNotifier.onPosted drives NotifyPostingInputPort.execute outside the phase after a"
                + " successful commit"),
        message);
    assertTrue(
        message.contains(
            "PostingNotifier.afterPosted drives NotifyPostingInputPort.execute after the commit"
                + " without a transaction of its own"),
        message);
    assertTrue(message.contains("PostingNotifier.viaHelper drives"), message);
  }

  /** A transactional listener passes; a synchronous listener that calls an output port passes. */
  @Test
  void aTransactionalListenerAndASynchronousTranslatorPass() {
    Fixtures.passes(FIXTURES + ".listeners.good", "DCA-HEX-017");
  }

  /** DCA-HEX-018: a controller and a REST endpoint class outside the incoming adapters. */
  @Test
  void aControllerOutsideTheIncomingAdaptersIsReported() {
    String message =
        Fixtures.failure(FIXTURES + ".controllerplace.bad", "DCA-HEX-018").getMessage();

    assertTrue(message.contains("LedgerController"), message);
    assertTrue(message.contains("LedgerResource"), message);
  }

  /** Controllers in the incoming adapters pass; a class only named like one is not selected. */
  @Test
  void controllersInTheIncomingAdaptersPass() {
    Fixtures.passes(FIXTURES + ".controllerplace.good", "DCA-HEX-018");
  }

  private static void checkUnderQuarkus(String pkg) {
    var layout =
        dev.domaincentric.dca.archunit.DcaLayout.forBasePackage(pkg)
            .withFrameworkAnnotations(
                dev.domaincentric.dca.archunit.FrameworkAnnotations.quarkus());
    var arch =
        dev.domaincentric.dca.archunit.DcaArchitecture.of(
            layout, new com.tngtech.archunit.core.importer.ClassFileImporter().importPackages(pkg));
    new HexagonalRules(layout).listenersThatDriveAnInputPortRunAfterTheCommit().check(arch);
  }

  /** DCA-HEX-017 under CDI: the observer phase sits on the parameter. */
  @Test
  void aCdiObserverThatDrivesAnInputPortOutsideTheCommitPhaseIsReported() {
    AssertionError error =
        org.junit.jupiter.api.Assertions.assertThrows(
            AssertionError.class, () -> checkUnderQuarkus(FIXTURES + ".listeners.bad"));
    String message = error.getMessage();

    assertTrue(
        message.contains(
            "CdiPostingNotifier.onPosted drives NotifyPostingInputPort.execute outside the phase"
                + " after a successful commit"),
        message);
    assertTrue(
        message.contains(
            "CdiPostingNotifier.afterPosted drives NotifyPostingInputPort.execute after the commit"
                + " without a transaction of its own"),
        message);
    assertTrue(
        message.contains(
            "CdiPostingNotifier.afterAnyEnd drives NotifyPostingInputPort.execute outside the phase"),
        message);
  }

  /** A CDI observer after a successful commit, in its own transaction, passes. */
  @Test
  void aCdiObserverAfterASuccessfulCommitInItsOwnTransactionPasses() {
    checkUnderQuarkus(FIXTURES + ".listeners.good");
  }

  /** DCA-HEX-019: an output port implemented in infrastructure and in the application. */
  @Test
  void anOutputPortImplementedOutsideTheOutgoingAdaptersIsReported() {
    String message = Fixtures.failure(FIXTURES + ".portplace.bad", "DCA-HEX-019").getMessage();

    assertTrue(message.contains("infrastructure.SmtpMailer"), message);
    assertTrue(message.contains("ConsoleMailer"), message);
  }

  /** An implementation in an outgoing adapter passes; a configuration wiring it, a lambda, too. */
  @Test
  void anOutputPortImplementedInAnOutgoingAdapterPasses() {
    Fixtures.passes(FIXTURES + ".portplace.good", "DCA-HEX-019");
  }

  /** DCA-HEX-016 lists name() and toString() on an enum of the inner layers. */
  @Test
  void anAdapterSpellingADomainEnumByItsMemberNameIsListed() {
    var observed = Fixtures.observed(FIXTURES + ".enumnames.bad", "DCA-HEX-016");

    assertTrue(
        observed.stream()
            .anyMatch(
                line -> line.contains("LedgerController.status(") && line.contains("(name())")),
        observed.toString());
    assertTrue(
        observed.stream()
            .anyMatch(
                line -> line.contains("LedgerController.label(") && line.contains("(toString())")),
        observed.toString());
    assertTrue(observed.size() == 3, observed.toString());
  }

  /**
   * DCA-HEX-016 in a concatenation: the member name called explicitly is listed; the value itself
   * concatenated reaches the platform as an Object and is not visible - the documented gap.
   */
  @Test
  void anExplicitMemberNameInAConcatenationIsListedTheBareValueIsNot() {
    var observed = Fixtures.observed(FIXTURES + ".enumnames.bad", "DCA-HEX-016");

    assertTrue(
        observed.stream()
            .anyMatch(
                line ->
                    line.contains("LedgerController.concatenatedName(")
                        && line.contains("(name())")),
        observed.toString());
    assertTrue(
        observed.stream().noneMatch(line -> line.contains("LedgerController.concatenated(")),
        observed.toString());
  }

  /** A code per value, and the name of an enum the adapter declares itself, are not listed. */
  @Test
  void anExplicitCodeAndAnAdapterEnumAreNotListed() {
    assertTrue(Fixtures.observed(FIXTURES + ".enumnames.good", "DCA-HEX-016").isEmpty());
  }

  /** DCA-HEX-020 lists an incoming adapter that branches on the caller's role in its own code. */
  @Test
  void anAdapterReadingTheCallersRoleIsListed() {
    var observed = Fixtures.observed(FIXTURES + ".authorization.bad", "DCA-HEX-020");

    assertTrue(
        observed.size() == 1
            && observed.get(0).contains("LedgerController.closeBooks(")
            && observed.get(0).contains("Caller.isUserInRole()")
            && observed.get(0).contains("@PreAuthorize"),
        observed.toString());
  }

  /** The claims-only check declared with the authorization annotation is not listed. */
  @Test
  void aCheckDeclaredOnTheRouteIsNotListed() {
    assertTrue(Fixtures.observed(FIXTURES + ".authorization.good", "DCA-HEX-020").isEmpty());
  }

  /** Without an authorization annotation in the preset there is no declarative form to advise. */
  @Test
  void anEmptyAuthorizationRoleSelectsNothing() {
    String pkg = FIXTURES + ".authorization.bad";
    var layout =
        dev.domaincentric.dca.archunit.DcaLayout.forBasePackage(pkg)
            .withFrameworkAnnotations(dev.domaincentric.dca.archunit.FrameworkAnnotations.none());
    var arch =
        dev.domaincentric.dca.archunit.DcaArchitecture.of(
            layout, new com.tngtech.archunit.core.importer.ClassFileImporter().importPackages(pkg));
    var rule =
        new HexagonalRules(layout)
            .rules().stream().filter(r -> r.id().equals("DCA-HEX-020")).findFirst().orElseThrow();

    assertTrue(rule.observe(arch).isEmpty());
  }

  /**
   * DCA-HEX-021: the outgoing adapter's call of a void method of the aggregate root is reported;
   * its queries are not.
   */
  @Test
  @DisplayName("DCA-HEX-021 reports an outgoing adapter that changes an aggregate")
  void outgoingAdaptersDoNotChangeAggregates() {
    String message = Fixtures.failure(FIXTURES + ".bad", "DCA-HEX-021").getMessage();

    assertTrue(
        message.contains("OrderArchiveExport.export(") && message.contains("Order.archive()"),
        message);
    assertTrue(message.lines().noneMatch(line -> line.contains("isArchived")), message);
    assertTrue(message.lines().noneMatch(line -> line.contains("Order.total()")), message);
    assertTrue(message.lines().noneMatch(line -> line.contains("Order.id()")), message);
    assertTrue(message.lines().noneMatch(line -> line.contains("clearDomainEvents")), message);
  }

  /** An outgoing adapter that only reads the aggregate passes. */
  @Test
  void anOutgoingAdapterThatOnlyReadsPasses() {
    Fixtures.passes(FIXTURES + ".good", "DCA-HEX-021");
  }

  /**
   * DCA-HEX-022: the port whose methods fall into two groups sharing no domain type is reported,
   * with each group's methods and the types that hold it; the method naming no domain type is in no
   * group.
   */
  @Test
  @DisplayName("DCA-HEX-022 reports an output port that serves unrelated concepts")
  void anOutputPortServingUnrelatedConceptsIsReported() {
    String message = Fixtures.failure(FIXTURES + ".godport.bad", "DCA-HEX-022").getMessage();

    assertTrue(message.contains("CustomerPricing has 2 method groups"), message);
    assertTrue(
        message.contains(
            "{findCustomer(CustomerId), saveCustomer(Customer)} held by Customer, CustomerId"),
        message);
    assertTrue(message.contains("{priceOf(String)} held by Price"), message);
    assertTrue(!message.contains("count"), message);
  }

  /**
   * A repository whose methods all name its aggregate, a port with a method naming no domain type,
   * a carrier whose own identity accessor stands apart and whose parcel collection links with the
   * parcel, overloads of one lookup and a one-method port all pass.
   */
  @Test
  void oneConceptAnUntypedMethodOverloadsAndAOneMethodPortPass() {
    Fixtures.passes(FIXTURES + ".godport.good", "DCA-HEX-022");
  }

  /**
   * DCA-HEX-023: a path list with a declared I/O failure, an optional file, an output stream
   * parameter, a reader bound through an inherited generic method and a declared unchecked I/O
   * failure are reported; a method of the same port naming none is not.
   */
  @Test
  @DisplayName("DCA-HEX-023 reports an output port whose signatures carry the medium")
  void anOutputPortCarryingTheMediumIsReported() {
    String message = Fixtures.failure(FIXTURES + ".medium.bad", "DCA-HEX-023").getMessage();

    assertTrue(
        message.contains("LoanFiles.loanFiles() carries java.io.IOException, java.nio.file.Path"),
        message);
    assertTrue(message.contains("LoanFiles.archived(LoanId) carries java.io.File"), message);
    assertTrue(
        message.contains("LoanFiles.write(LoanId, OutputStream) carries java.io.OutputStream"),
        message);
    assertTrue(message.contains("MemberText.open() carries java.io.BufferedReader"), message);
    assertTrue(
        message.contains("MemberText.flush() carries java.io.UncheckedIOException"), message);
    assertTrue(!message.contains("count()"), message);
  }

  /**
   * A repository speaking the model with an adapter that reads files, and a port that inherits a
   * platform close() pass.
   */
  @Test
  void anOutputPortSpeakingTheModelPasses() {
    Fixtures.passes(FIXTURES + ".medium.good", "DCA-HEX-023");
  }
}
