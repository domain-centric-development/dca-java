package dev.domaincentric.dca.archunit.rules;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaFieldAccess;
import com.tngtech.archunit.core.domain.JavaGenericArrayType;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.domain.JavaTypeVariable;
import com.tngtech.archunit.core.domain.JavaWildcardType;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import dev.domaincentric.dca.archunit.DcaArchitecture;
import dev.domaincentric.dca.archunit.DcaLayout;
import dev.domaincentric.dca.archunit.DcaMarker;
import dev.domaincentric.dca.archunit.DcaMarkers;
import dev.domaincentric.dca.archunit.DcaRule;
import dev.domaincentric.dca.archunit.DcaRuleSet;
import dev.domaincentric.dca.archunit.DcaRuleViolation;
import dev.domaincentric.dca.archunit.FrameworkAnnotations;
import dev.domaincentric.dca.buildingblocks.hexagonal.port.in.InputPort;
import java.util.ArrayList;
import java.util.List;

/**
 * Hexagonal Architecture (Ports and Adapters) rules: separation between ports and adapters,
 * incoming adapters drive the application through its input ports, outgoing adapters implement
 * outbound ports, adapters never talk to each other directly, incoming adapters stay inside their
 * own bounded context and do not operate the domain through its services, and outgoing adapters
 * never drive the application.
 */
public final class HexagonalRules implements DcaRuleSet {

  private final DcaLayout layout;
  private final List<DcaRule> rules;

  public HexagonalRules(DcaLayout layout) {
    this.layout = layout;
    this.rules =
        List.of(
            domainMustNotAccessAdapters(),
            applicationMustNotAccessAdapters(),
            controllersMustNotAccessRepositories(),
            incomingAdaptersMustNotUseInfrastructureImplementations(),
            outgoingAdaptersMustNotUseInfrastructureImplementations(),
            adaptersMustNotCommunicateDirectly(),
            incomingAdaptersStayInOwnContext(),
            repositoryClassesResideInOutgoingAdapter(),
            sharedOutputPortsExtendOutputPort(),
            outputPortsMustNotResideInDomain(),
            incomingAdaptersMustDependOnInputPortsNotUseCaseClasses(),
            incomingAdaptersMustNotDependOnDomainServices(),
            outgoingAdaptersMustNotDependOnInputPorts(),
            getHandlersDriveNoCommand(),
            adaptersPublishNoEnumMemberName(),
            listenersThatDriveAnInputPortRunAfterTheCommit(),
            controllersResideInIncomingAdapters(),
            outputPortImplementationsResideInOutgoingAdapters(),
            claimsOnlyAuthorizationIsDeclaredOnTheRoute(),
            outgoingAdaptersDoNotChangeAggregates(),
            outputPortsServeOneConcept(),
            outputPortsCarryNoMediumType());
  }

  /**
   * The names of the methods through which code asks whether the caller holds a role or an
   * authority - a request's {@code isUserInRole}, a principal's {@code isInRole}, a security
   * expression's {@code hasRole}. Matched by name on any owner, so the rule names no framework
   * type. A method that only hands the roles over ({@code roles()}, {@code getAuthorities()}) is no
   * question: an adapter that issues a token or builds a principal passes roles on without deciding
   * anything.
   */
  private static final java.util.regex.Pattern ROLE_ACCESSOR =
      java.util.regex.Pattern.compile("is(User)?InRole|has(Any)?(Role|Authority)");

  /**
   * DCA-HEX-020. A check that reads nothing but the caller's roles or claims is declared on the
   * route, with the framework's own authorization annotation - not decided by a branch in the
   * adapter's code, where it renders whatever status the branch writes and nobody sees it in the
   * route's declaration.
   */
  public DcaRule claimsOnlyAuthorizationIsDeclaredOnTheRoute() {
    return DcaRule.informational(
            "DCA-HEX-020",
            "Diagnostic: incoming adapters that read the caller's roles in their own code",
            "A check that reads nothing but the caller's roles or claims - is this caller staff? -"
                + " is a property of the exposure and is declared on the route, with the"
                + " framework's authorization annotation, where a reader of the route sees it and"
                + " the framework answers an unauthenticated and an unauthorized caller apart. A"
                + " branch on the caller's roles inside the adapter's code hides the gate and"
                + " renders whatever status the branch writes. A check that needs the stored data -"
                + " is this yours? - is not claims-only and belongs to the use case",
            arch -> {
              if (layout.frameworkAnnotations().authorizationAnnotation().isEmpty()) {
                return List.of();
              }
              java.util.Set<String> observed = new java.util.TreeSet<>();
              for (JavaClass adapter : arch.classes()) {
                if (!arch.inIncomingAdapter().test(adapter)) {
                  continue;
                }
                for (JavaMethodCall call : adapter.getMethodCallsFromSelf()) {
                  if (call.getOrigin().getName().equals("$deserializeLambda$")
                      || !ROLE_ACCESSOR.matcher(call.getName()).matches()) {
                    continue;
                  }
                  observed.add(
                      call.getOrigin().getFullName()
                          + " reads the caller's roles through "
                          + call.getTargetOwner().getSimpleName()
                          + "."
                          + call.getName()
                          + "() - declare a claims-only check on the route with "
                          + String.join(
                              " or ",
                              layout.frameworkAnnotations().authorizationAnnotation().stream()
                                  .map(a -> "@" + a.substring(a.lastIndexOf('.') + 1))
                                  .toList())
                          + "; a check that needs the stored data belongs to the use case");
                }
              }
              return new ArrayList<>(observed);
            })
        .experimental()
        .selecting(
            "Classes in the incoming adapter layer of every module root - by default"
                + " <module>.adapter.incoming.. - and their method calls, lambdas and nested"
                + " classes included. Nothing is selected when the configured"
                + " authorization-annotation role is empty: without a declarative form there is"
                + " nothing to advise.")
        .checking(
            "Informational diagnostic only: lists every call of a method whose name asks"
                + " whether the caller holds a role or an authority - isUserInRole, isInRole,"
                + " hasRole, hasAnyRole, hasAuthority, hasAnyAuthority - on any owner, and never"
                + " fails. An expression inside the authorization annotation is a string, not a"
                + " call, and is not listed. A method that only hands the roles over - roles(),"
                + " getAuthorities() - is not listed, so an adapter that issues a token or builds"
                + " the caller's principal passes; for the same reason a role compared by the"
                + " adapter itself - roles().contains(\"STAFF\") - is not seen, nor is a helper of"
                + " the project's own - isAdmin(), isStaff() - declared outside the incoming"
                + " adapter.");
  }

  @Override
  public String name() {
    return "hexagonal";
  }

  @Override
  public List<DcaRule> rules() {
    return rules;
  }

  /**
   * Pattern of event consumers - the incoming adapters that react to other modules' integration
   * events; every segment comes from the layout.
   */
  private String eventConsumerPattern() {
    return layout.incomingEventAdapterPattern();
  }

  public DcaRule domainMustNotAccessAdapters() {
    return DcaRule.of(
            "DCA-HEX-001",
            "Classes from the domain should not access port adapters",
            "Domain should not depend on adapters (ports and adapters pattern)",
            arch ->
                noClasses()
                    .that(arch.inDomainModel())
                    .should()
                    .dependOnClassesThat(arch.inAdapter())
                    .allowEmptyShould(true))
        .selecting(
            "Classes in <module>.domain.model.. of every module root - the domain model"
                + " package, not the whole domain layer.")
        .checking(
            "No dependency on a class in <module>.adapter.. of any module root, incoming or"
                + " outgoing. Domain classes outside the model package (domain services, events) are"
                + " not selected. An empty selection passes.");
  }

  public DcaRule applicationMustNotAccessAdapters() {
    return DcaRule.of(
            "DCA-HEX-002",
            "Application Services should not access port adapters",
            "Application services should only depend on domain and outbound ports, not adapters",
            arch ->
                noClasses()
                    .that(arch.inApplication())
                    .should()
                    .dependOnClassesThat(arch.inAdapter())
                    .allowEmptyShould(true))
        .selecting(
            "Classes in <module>.application.. of every module root, application.shared"
                + " included.")
        .checking(
            "No dependency on a class in <module>.adapter.. of any module root. An empty"
                + " selection passes.");
  }

  public DcaRule controllersMustNotAccessRepositories() {
    return DcaRule.of(
            "DCA-HEX-003",
            "Controllers and Resources must never access repositories directly",
            "Controllers must go through use cases (input ports), never directly to repositories",
            arch ->
                noClasses()
                    .that()
                    .haveSimpleNameEndingWith(layout.controllerSuffix())
                    .or()
                    .haveSimpleNameEndingWith(layout.restControllerSuffix())
                    .or(
                        AnnotationRoles.annotatedWithAny(
                            layout.frameworkAnnotations().webController(),
                            layout.frameworkAnnotations().restController()))
                    .should()
                    .dependOnClassesThat(arch.layout().markers().is("repository"))
                    .allowEmptyShould(true))
        .selecting(
            "Classes anywhere on the classpath under scan whose simple name ends with the"
                + " configured controller suffix or with the configured REST-controller suffix."
                + " Also selected by configured web-controller or REST-controller role annotation; not restricted to adapter packages.")
        .checking(
            "No dependency on a class assignable to Repository - the port interface or an"
                + " implementation. Other output ports (Store, event publishers) are not checked; a"
                + " controller that reaches a repository through another class is not reported. An"
                + " empty selection passes.");
  }

  public DcaRule incomingAdaptersMustNotUseInfrastructureImplementations() {
    return DcaRule.of(
            "DCA-HEX-004",
            "Incoming Adapters must only use outbound ports (not infrastructure implementations)",
            "Incoming adapters should only use outbound ports declared as interfaces (port.out), not"
                + " infrastructure implementation details",
            arch ->
                noClasses()
                    .that(arch.inIncomingAdapter())
                    .should()
                    .dependOnClassesThat(arch.infrastructureImplementation())
                    .allowEmptyShould(true))
        .selecting("Classes in <module>.adapter.incoming.. of every module root.")
        .checking(
            "No dependency on a class in an infrastructure package: the global"
                + " base.infrastructure or an isolated module's own <module>.infrastructure, the"
                + " package itself or any sub-package with an exact segment boundary. The shared"
                + " kernel's infrastructure package does not count as an infrastructure"
                + " implementation. An empty selection passes.");
  }

  public DcaRule outgoingAdaptersMustNotUseInfrastructureImplementations() {
    return DcaRule.check(
            "DCA-HEX-005",
            "Outgoing adapters must not use another module's infrastructure",
            "Technical infrastructure reuse preserves module isolation",
            arch -> {
              CollectedViolations violations =
                  CollectedViolations.withHeader(
                      "Outgoing adapters must not use another module's infrastructure\nbecause"
                          + " technical infrastructure reuse preserves module isolation");
              for (var adapter : arch.classes()) {
                if (!arch.inOutgoingAdapter().test(adapter)) continue;
                String owner = arch.moduleRootOf(adapter);
                for (var dependency : adapter.getDirectDependenciesFromSelf()) {
                  var target = dependency.getTargetClass();
                  String targetOwner =
                      arch.isolatedModuleRoots().stream()
                          .filter(
                              root ->
                                  target.getPackageName().equals(layout.infrastructurePackage(root))
                                      || target
                                          .getPackageName()
                                          .startsWith(layout.infrastructurePackage(root) + "."))
                          .findFirst()
                          .orElse(layout.basePackage());
                  if (arch.infrastructureImplementation().test(target)
                      && !java.util.Objects.equals(owner, targetOwner)
                      && !layout.basePackage().equals(targetOwner))
                    violations.add(dependency.getDescription());
                }
              }
              violations.throwIfAny();
            })
        .selecting("Classes in every module's outgoing adapter package.")
        .checking(
            "Dependencies on global infrastructure and the adapter's own module infrastructure pass; infrastructure of another module fails. Module boundaries use exact package segments.");
  }

  public DcaRule adaptersMustNotCommunicateDirectly() {
    return DcaRule.of(
            "DCA-HEX-006",
            "Incoming port adapters must not depend directly on outgoing port adapters"
                + " within the same context",
            "Port adapters should communicate through application services, not directly (event"
                + " consumers are the exception)",
            arch ->
                noClasses()
                    .that(arch.inIncomingAdapter())
                    .and()
                    .resideOutsideOfPackage(eventConsumerPattern())
                    .should()
                    .dependOnClassesThat(arch.inOutgoingAdapter())
                    .allowEmptyShould(true))
        .selecting(
            "Classes in <module>.adapter.incoming.. of every module root, excluding those"
                + " below the configured event-consumer sub-package (adapter.incoming.event by"
                + " default).")
        .checking(
            "No dependency on a class in <module>.adapter.outgoing.. of any module root. The"
                + " reverse direction (an outgoing adapter using an incoming one) and dependencies"
                + " between two incoming or two outgoing adapters are not checked. An empty"
                + " selection passes.");
  }

  public DcaRule incomingAdaptersStayInOwnContext() {
    return DcaRule.check(
            "DCA-HEX-007",
            "Incoming adapters depend on no other module, except event consumers on the events"
                + " they subscribe to",
            "An incoming adapter drives its own module only: a controller that needs a sibling's"
                + " data goes through its own use case, output port and outgoing adapter to the"
                + " sibling's published api - only a subscription legitimately meets a foreign"
                + " contract on the incoming side",
            arch -> {
              // Structural, over every module that owns a DCA layer - declared as a bounded context
              // or not - so an undeclared module can neither reach out nor be reached into.
              List<ArchRule> perModule = new ArrayList<>();
              for (String module : arch.isolatedModuleRoots()) {
                String[] otherModules = arch.moduleRootPatternsExcluding(module);
                if (otherModules.length == 0) {
                  continue;
                }
                perModule.add(
                    noClasses()
                        .that(arch.inLayerOf(DcaLayout.Layer.INCOMING_ADAPTER, module))
                        .and()
                        .resideOutsideOfPackage(eventConsumerPattern())
                        .should()
                        .dependOnClassesThat()
                        .resideInAnyPackage(otherModules)
                        .allowEmptyShould(true)
                        .because(
                            "Incoming adapters in module '"
                                + arch.contextName(module)
                                + "' drive their own module only - reach a sibling through an"
                                + " own use case, output port and outgoing adapter"));
              }
              CollectedViolations.check(perModule, arch.classes());
            })
        .selecting(
            "Per isolated module root - every module root except the shared kernel, declared"
                + " a bounded context or not: classes in <module>.adapter.incoming.., excluding"
                + " those below the configured event-consumer sub-package (adapter.incoming.event"
                + " by default), which are the exemption. A module that is the only isolated module"
                + " is skipped.")
        .checking(
            "No dependency on any class in another isolated module root (<other>..), its"
                + " published api and events packages included - the allow-list DCA-STR-006 grants"
                + " outgoing adapters does not apply on the incoming side. Event consumers are not"
                + " selected and so may depend on the events they subscribe to. Dependencies on the"
                + " shared kernel and on packages outside every module root are not checked."
                + " Findings of all modules are collected and reported together; a module without"
                + " incoming adapters passes.");
  }

  public DcaRule repositoryClassesResideInOutgoingAdapter() {
    return DcaRule.of(
            "DCA-HEX-008",
            "Classes named *Repository must reside in the outgoing adapter package (name-based discovery of unmarked repositories)",
            "Repository implementations are secondary adapters (outgoing ports)",
            arch ->
                classes()
                    .that()
                    .haveSimpleNameEndingWith("Repository")
                    .and()
                    .areNotInterfaces()
                    .should(LayerConditions.be(arch.inOutgoingAdapter()))
                    .allowEmptyShould(true))
        .selecting(
            "Non-interface classes anywhere on the classpath under scan whose simple name"
                + " ends with Repository - implementations and abstract base classes alike. The"
                + " Repository port interfaces themselves are not selected.")
        .checking(
            "Each resides in <module>.adapter.outgoing.. of some module root. Whether the"
                + " class implements a Repository port is not checked - only the name is. An empty"
                + " selection passes.");
  }

  public DcaRule sharedOutputPortsExtendOutputPort() {
    return DcaRule.of(
            "DCA-HEX-009",
            "Output Ports in application.shared must extend OutputPort",
            "Top-level interfaces in application.shared are output ports and must extend OutputPort to"
                + " be part of the port hierarchy. Nested interfaces (e.g. IdentityProvider.Identity)"
                + " are part of their enclosing port's contract, not ports themselves",
            arch ->
                classes()
                    .that(arch.inSharedOutputPorts())
                    .and()
                    .areInterfaces()
                    .and()
                    .areTopLevelClasses()
                    .and()
                    .haveSimpleNameNotEndingWith("package-info")
                    .should(LayerConditions.be(arch.layout().markers().is("outputPort")))
                    .allowEmptyShould(true))
        .selecting(
            "Top-level interfaces in <module>.application.<shared>.. of every module root,"
                + " excluding package-info. Nested interfaces are not selected - they belong to"
                + " their enclosing port's contract.")
        .checking(
            "The interface is assignable to OutputPort, directly or through Repository,"
                + " Store, DomainEventPublisher, IntegrationEventPublisher or another OutputPort"
                + " sub-interface. Classes, records and enums in application.shared are not checked."
                + " An empty selection passes. The rule presumes the vocabulary has a common port"
                + " root: withOutputPort must be set whenever any port role is, because every port"
                + " of the project is measured against it. A vocabulary that has no such root has"
                + " nothing this rule can assert - switch the id off rather than pointing the role"
                + " at an unrelated type.");
  }

  public DcaRule incomingAdaptersMustDependOnInputPortsNotUseCaseClasses() {
    return DcaRule.of(
            "DCA-HEX-011",
            "Incoming Adapters must depend on input port interfaces, not on use case classes",
            "A driving adapter drives the application through its port. Injecting the concrete"
                + " implementation instead couples the adapter to one realisation of the use case,"
                + " defeats the Dependency Inversion Principle the port exists for, and makes the"
                + " adapter untestable without the real use case and everything it depends on",
            arch ->
                noClasses()
                    .that(arch.inIncomingAdapter())
                    .should()
                    .dependOnClassesThat(useCaseImplementations(arch.layout().markers()))
                    .allowEmptyShould(true))
        .selecting(
            "Classes in <module>.adapter.incoming.. of every module root, event consumers"
                + " included.")
        .checking(
            "No dependency on a use case implementation: a non-interface class assignable to"
                + " InputPort, directly or through a *InputPort interface - abstract base classes"
                + " included. Depending on the input port interfaces themselves is what the rule"
                + " expects. An empty selection passes.");
  }

  /** A use case implementation: a class (never an interface) behind an {@link InputPort}. */
  private static DescribedPredicate<JavaClass> useCaseImplementations(DcaMarkers markers) {
    return new DescribedPredicate<>("are use case implementations rather than input ports") {
      @Override
      public boolean test(JavaClass javaClass) {
        return !javaClass.isInterface() && markers.is("inputPort").test(javaClass);
      }
    };
  }

  public DcaRule outputPortsMustNotResideInDomain() {
    return DcaRule.of(
            "DCA-HEX-010",
            "Output ports must not reside in the domain layer",
            "output ports (Repository, Store, OutputPort) are an application-layer concern and must live"
                + " in application/shared/, not domain/",
            arch ->
                noClasses()
                    .that(arch.layout().markers().is("outputPort"))
                    .and()
                    .areInterfaces()
                    .should(LayerConditions.be(arch.inDomain()))
                    .allowEmptyShould(true))
        .selecting(
            "Interfaces anywhere on the classpath under scan that are assignable to"
                + " OutputPort - the building-block port interfaces themselves included.")
        .checking(
            "None resides in <module>.domain.. of any module root. Classes implementing an"
                + " output port are not selected; where an interface outside the domain has to live"
                + " is not checked here. An empty selection passes.");
  }

  /**
   * Selects incoming adapters only, event consumers included: they translate and call an input port
   * like every other driving adapter. Outgoing adapters are deliberately outside the selection.
   */
  public DcaRule incomingAdaptersMustNotDependOnDomainServices() {
    return DcaRule.of(
            "DCA-HEX-012",
            "Incoming Adapters must not depend on domain services",
            "An incoming adapter translates external input, calls an input port and formats its result."
                + " Injecting or invoking a domain service bypasses the application boundary; the use"
                + " case owns that collaboration and puts its outcome into the result. Outgoing adapters"
                + " are outside this rule - repositories and other driven adapters may construct or"
                + " reconstitute domain objects while implementing output ports",
            arch ->
                noClasses()
                    .that(arch.inIncomingAdapter())
                    .should()
                    .dependOnClassesThat(arch.layout().markers().is("domainService"))
                    .allowEmptyShould(true))
        .selecting(
            "Classes in <module>.adapter.incoming.. of every module root, event consumers"
                + " included. Outgoing adapters are not selected.")
        .checking(
            "No dependency on a class assignable to DomainService - the building-block marker"
                + " interface, any sub-interface of it and every class implementing one. A domain"
                + " class without the marker is not a domain service by this rule. Injecting it,"
                + " calling it or naming it in a signature all count as a dependency. An empty"
                + " selection passes.",
            "move the collaboration into the use case and carry its outcome in the result;"
                + " DCA-ADV-021 holds the same for every caller outside the application");
  }

  /**
   * The direction of an adapter is decided by who calls whom: an adapter that invokes an input port
   * drives the application and is incoming, whatever package it sits in.
   */
  public DcaRule outgoingAdaptersMustNotDependOnInputPorts() {
    return DcaRule.of(
            "DCA-HEX-013",
            "Outgoing Adapters must not depend on input ports",
            "An outgoing adapter is driven: the application calls it through an output port. One that"
                + " calls an input port drives the application instead - it is an incoming adapter"
                + " filed on the wrong side, and the call it makes runs a second use case from inside"
                + " the first one's outgoing edge",
            arch ->
                noClasses()
                    .that(arch.inOutgoingAdapter())
                    .should()
                    .dependOnClassesThat(arch.layout().markers().is("inputPort"))
                    .allowEmptyShould(true))
        .selecting("Classes in <module>.adapter.outgoing.. of every module root.")
        .checking(
            "No dependency on a type assignable to InputPort - the input port interfaces and the use"
                + " case classes implementing them, of any module. Calling another module's published"
                + " api is not a dependency on an input port, even where that api delegates to one"
                + " - only direct dependencies are read. An empty selection passes.",
            "move the class to the incoming adapter package, or let the use case reach the"
                + " capability through an output port");
  }

  /**
   * DCA-HEX-014. The command is recognised by its input, as DCA-USE-002 and DCA-USE-004 recognise
   * it: the input port takes a type whose simple name ends with {@code Command}.
   */
  public DcaRule getHandlersDriveNoCommand() {
    List<String> webControllers = layout.frameworkAnnotations().webController();
    List<String> restControllers = layout.frameworkAnnotations().restController();
    List<String> getMapping = layout.frameworkAnnotations().getMapping();
    return DcaRule.of(
            "DCA-HEX-014",
            "GET handlers must not drive an input port that takes a command",
            "A state-changing use case is reached only by an unsafe HTTP method, never by GET."
                + " Links, prefetching, crawlers and cross-site navigation issue GET requests on"
                + " their own; a GET that runs a command changes state nobody asked to change. A"
                + " handler that names no HTTP method answers GET as well",
            arch ->
                classes()
                    .that(arch.inIncomingAdapter())
                    .and(AnnotationRoles.annotatedWithAny(webControllers, restControllers))
                    .should(driveNoCommandFromGet(getMapping, layout.markers()))
                    .allowEmptyShould(true))
        .experimental()
        .selecting(
            "Classes in <module>.adapter.incoming.. of every module root that are directly"
                + " annotated with one of the configured web-controller or REST-controller"
                + " stereotypes; within them,"
                + " the methods carrying, directly or as a meta-annotation, an annotation of the"
                + " configured GET-mapping role - or, for an entry that names an attribute value, an"
                + " annotation of that type whose attribute holds the value (a general mapping"
                + " annotation restricted to GET), and for an entry that names an attribute without a"
                + " value, an annotation of that type whose attribute holds none (a general mapping"
                + " that names no HTTP method). The values of the same annotation on the declaring"
                + " class count as well; a class-level mapping alone makes no method a handler. A"
                + " mapping that names no HTTP method answers every method, GET included, and counts"
                + " as a GET handler.")
        .checking(
            "No such method - or a method of the same class it reaches through calls within the"
                + " class - calls a type assignable to the configured input-port role whose input is"
                + " a command (the configured command role, by default a simple name ending with"
                + " Command): a parameter of the called method, of a public method of the port, or a"
                + " type argument of the input port it extends. A mapping that names no"
                + " HTTP method is checked like a GET handler. With empty web-controller and"
                + " REST-controller roles, or an empty GET-mapping role, nothing is selected and the"
                + " rule passes.",
            "map the handler to POST, PUT or DELETE, or let the GET handler ask a query");
  }

  private static ArchCondition<JavaClass> driveNoCommandFromGet(
      List<String> getMapping, DcaMarkers markers) {
    return new ArchCondition<>("drive no command from a GET handler") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        IntraClassCalls calls = new IntraClassCalls(item);
        for (JavaCodeUnit handler : item.getCodeUnits()) {
          String mapping = AnnotationRoles.matchingEntry(handler, getMapping);
          if (mapping == null) {
            continue;
          }
          java.util.Set<String> commands = new java.util.TreeSet<>();
          for (JavaCodeUnit unit : calls.reachableFrom(handler)) {
            for (JavaMethodCall call : unit.getMethodCallsFromSelf()) {
              JavaClass owner = call.getTargetOwner();
              if (markers.is("inputPort").test(owner) && takesCommand(call, markers)) {
                commands.add(owner.getSimpleName() + "." + call.getName());
              }
            }
          }
          if (!commands.isEmpty()) {
            events.add(
                SimpleConditionEvent.violated(
                    item,
                    item.getName()
                        + "."
                        + handler.getName()
                        + " handles "
                        + FrameworkAnnotations.describe(mapping)
                        + " and drives a command through "
                        + String.join(", ", commands)));
          }
        }
      }
    };
  }

  private static boolean takesCommand(JavaMethodCall call, DcaMarkers markers) {
    return call.getTarget().getRawParameterTypes().stream().anyMatch(markers.is("command"))
        || TypeInspection.takesInput(
            call.getTargetOwner(), markers.is("inputPort"), markers.is("command"));
  }

  /**
   * DCA-HEX-017. A reaction to an event drives a use case after the publishing transaction
   * committed, in a transaction of its own. A listener method is found through the event-listener
   * role; the call to an input port is followed through the class's own helpers.
   */
  public DcaRule listenersThatDriveAnInputPortRunAfterTheCommit() {
    FrameworkAnnotations roles = layout.frameworkAnnotations();
    return DcaRule.of(
            "DCA-HEX-017",
            "Event listeners that drive an input port must run after the commit in their own"
                + " transaction",
            "A reaction to an event changes state or performs an external effect through a use"
                + " case. Run inside the transaction that raised the event, it changes a second"
                + " aggregate in the first one's transaction, a failure in the reaction rolls back"
                + " the fact that caused it, and a retry of the request runs the reaction again. A"
                + " listener that only translates or measures calls output ports and may run in"
                + " that transaction",
            arch ->
                classes()
                    .should(driveAnInputPortOnlyAfterTheCommit(roles, layout.markers()))
                    .allowEmptyShould(true))
        .experimental()
        .selecting(
            "Classes of every module root; within them, the methods carrying, directly or as a"
                + " meta-annotation, an annotation of the configured event-listener role - on the"
                + " method or on one of its parameters, where CDI puts its observer. With an"
                + " empty event-listener or transactional-event-listener role nothing is selected"
                + " and the rule passes.")
        .checking(
            "A selected method that - itself or a method of the same class it reaches through"
                + " calls within the class - calls a type assignable to the configured input-port"
                + " role carries, directly or as a meta-annotation, an annotation of the configured"
                + " transactional-event-listener role - on the method or a parameter; an entry"
                + " <annotation>#<attribute>=<value> asks for that attribute value, as CDI's"
                + " observer phase - and an annotation of the configured"
                + " transactional role on the method or its class. The rule reads the listener's"
                + " phase and transaction, not whether a durable publication store backs it; an"
                + " input port reached through a second class is not followed. An empty selection"
                + " passes.",
            "deliver the reaction after the commit in its own transaction - a transactional event"
                + " listener backed by an outbox or an event publication registry - or let the"
                + " listener call only output ports");
  }

  private static ArchCondition<JavaClass> driveAnInputPortOnlyAfterTheCommit(
      FrameworkAnnotations roles, DcaMarkers markers) {
    return new ArchCondition<>("drive an input port only after the commit") {
      @Override
      public void check(JavaClass item, ConditionEvents events) {
        if (roles.eventListener().isEmpty() || roles.transactionalEventListener().isEmpty()) {
          return;
        }
        IntraClassCalls calls = null;
        for (JavaCodeUnit listener : item.getCodeUnits()) {
          if (AnnotationRoles.listenerEntry(listener, roles.eventListener()) == null) {
            continue;
          }
          if (calls == null) {
            calls = new IntraClassCalls(item);
          }
          java.util.Set<String> ports = new java.util.TreeSet<>();
          for (JavaCodeUnit unit : calls.reachableFrom(listener)) {
            for (JavaMethodCall call : unit.getMethodCallsFromSelf()) {
              JavaClass owner = call.getTargetOwner();
              if (markers.is("inputPort").test(owner)) {
                ports.add(owner.getSimpleName() + "." + call.getName());
              }
            }
          }
          if (ports.isEmpty()) {
            continue;
          }
          boolean afterCommit =
              AnnotationRoles.listenerEntry(listener, roles.transactionalEventListener()) != null;
          boolean ownTransaction =
              AnnotationRoles.isMetaAnnotatedWithAny(listener, roles.transactional())
                  || AnnotationRoles.isMetaAnnotatedWithAny(item, roles.transactional());
          if (!afterCommit || !ownTransaction) {
            events.add(
                SimpleConditionEvent.violated(
                    item,
                    item.getName()
                        + "."
                        + listener.getName()
                        + " drives "
                        + String.join(", ", ports)
                        + (afterCommit
                            ? " after the commit without a transaction of its own"
                            : " outside the phase after a successful commit - inside the"
                                + " transaction that raised the event, or whatever its outcome")));
          }
        }
      }
    };
  }

  /**
   * DCA-HEX-018. A controller is an incoming adapter: it lives where the incoming adapters live, or
   * every rule that selects incoming adapters passes it by.
   */
  public DcaRule controllersResideInIncomingAdapters() {
    List<String> webControllers = layout.frameworkAnnotations().webController();
    List<String> restControllers = layout.frameworkAnnotations().restController();
    return DcaRule.of(
            "DCA-HEX-018",
            "Controllers must reside in an incoming adapter package",
            "A controller turns a request into a command or a query and is an incoming adapter."
                + " Outside the incoming adapter packages it is outside the selection of every rule"
                + " written for incoming adapters - the GET-handler rule, the controller naming"
                + " rules, the boundary rules - and passes them all",
            arch ->
                classes()
                    .that()
                    .areNotInterfaces()
                    .and(AnnotationRoles.annotatedWithAny(webControllers, restControllers))
                    .should(LayerConditions.be(arch.inIncomingAdapter()))
                    .allowEmptyShould(true))
        .experimental()
        .selecting(
            "Non-interface classes anywhere on the classpath under scan that are directly annotated"
                + " with one of the configured web-controller or REST-controller stereotypes. An"
                + " interface carrying the same annotation - a declarative REST client in an outgoing"
                + " adapter - is not selected, and a class is not selected for its name. With empty web-controller and REST-controller roles"
                + " nothing is selected and the rule passes.")
        .checking(
            "Each resides in <module>.adapter.incoming.. of some module root. Where in the incoming"
                + " adapters it sits - which protocol segment - is not checked.",
            "move the controller into the incoming adapter package of its module");
  }

  /**
   * DCA-HEX-019. Every implementation of an output port is an outgoing adapter. The composition
   * root wires an implementation to its port and holds none itself - except the bridge that hands a
   * port a second use case: it implements an output port and drives an input port, so it is wiring,
   * and in Java usually a lambda that is no class at all.
   */
  public DcaRule outputPortImplementationsResideInOutgoingAdapters() {
    return DcaRule.check(
            "DCA-HEX-019",
            "Output port implementations are placed in the outgoing adapters",
            "An output port is what the application needs from outside; whatever implements it is an"
                + " outgoing adapter - the implemented port says so. An implementation placed in the"
                + " infrastructure package, the application, the domain or in no layer at all is"
                + " outside the selection of every rule written for outgoing adapters, and"
                + " infrastructure then holds behaviour instead of wiring alone",
            arch -> {
              CollectedViolations violations =
                  CollectedViolations.withHeader(
                      "Output port implementations are placed in the outgoing adapters\nbecause"
                          + " whatever implements an output port is an outgoing adapter");
              var outputPort = arch.layout().markers().is("outputPort");
              var inputPort = arch.layout().markers().is("inputPort");
              for (var type : arch.classes()) {
                if (type.isInterface() || !outputPort.test(type)) {
                  continue;
                }
                var placement = arch.placement(type);
                if (placement.isEmpty()) {
                  violations.add(
                      type.getName()
                          + " implements an output port but sits in no layer - declare the layer"
                          + " of its package (DCA-LAY-007 lists such classes), or switch the"
                          + " hexagonal set off while the project has no layers");
                  continue;
                }
                if (placement.get().layer() == DcaLayout.Layer.OUTGOING_ADAPTER) {
                  continue;
                }
                boolean bridge =
                    placement.get().layer() == DcaLayout.Layer.INFRASTRUCTURE
                        && type.getDirectDependenciesFromSelf().stream()
                            .anyMatch(d -> inputPort.test(d.getTargetClass()));
                if (!bridge) {
                  violations.add(
                      type.getName()
                          + " implements an output port but is placed in the "
                          + placement.get().layer().role()
                          + " layer ("
                          + placement.get().source().name().toLowerCase(java.util.Locale.ROOT)
                          + " "
                          + placement.get().layerPackage()
                          + ")");
                }
              }
              violations.throwIfAny();
            })
        .experimental()
        .selecting(
            "Non-interface classes anywhere under scan assignable to the output-port role -"
                + " repositories, stores, event publishers and every other output port alike,"
                + " abstract base classes and anonymous classes included. A lambda or a method"
                + " reference is no class under scan and is not selected. Not selected: a class in"
                + " an infrastructure package that depends on a type assignable to the input-port"
                + " role - the bridge that hands an output port a second use case, which is wiring.")
        .checking(
            "Each is placed in the outgoing adapter layer - by default <module>.adapter.outgoing..,"
                + " or wherever the layout's outgoing-adapter marker places it; a class the layout"
                + " places in no layer is reported as well. DCA-TAC-015 and"
                + " DCA-TAC-020 hold repositories and stores the same way in the tactical set.",
            "move the implementation into the outgoing adapter layer of its module; the"
                + " configuration in infrastructure only wires it to its port");
  }

  public DcaRule adaptersPublishNoEnumMemberName() {
    return DcaRule.informational(
            "DCA-HEX-016",
            "Diagnostic: adapters that publish an enum by its member name",
            "A value an adapter publishes from an enum is spelled explicitly - a code per value on"
                + " the enum or a mapping in the adapter - never derived from the member's name."
                + " Renaming a member is a refactoring inside the code and must not change what a"
                + " client reads",
            arch -> {
              var inner = arch.inDomain().or(arch.inApplication());
              java.util.Set<String> observed = new java.util.TreeSet<>();
              for (JavaClass adapter : arch.classes()) {
                if (!arch.inAdapter().test(adapter)) {
                  continue;
                }
                for (JavaMethodCall call : adapter.getMethodCallsFromSelf()) {
                  JavaClass owner = call.getTargetOwner();
                  // the compiler's lambda deserialisation repeats the calls of a lambda's body
                  if (call.getOrigin().getName().equals("$deserializeLambda$")) {
                    continue;
                  }
                  if ((call.getName().equals("name") || call.getName().equals("toString"))
                      && call.getTarget().getRawParameterTypes().isEmpty()
                      && owner.isEnum()
                      && inner.test(owner)) {
                    observed.add(
                        call.getOrigin().getFullName()
                            + " spells "
                            + owner.getSimpleName()
                            + " by its member name ("
                            + call.getName()
                            + "()) - give the enum a code per value, or map it in the adapter");
                  }
                }
              }
              return new ArrayList<>(observed);
            })
        .experimental()
        .selecting(
            "Classes in <module>.adapter.. of every module root, incoming and outgoing, and their"
                + " method calls whose target is an enum declared in <module>.domain.. or"
                + " <module>.application..")
        .checking(
            "Informational diagnostic only: lists every call of name() or toString() on such an"
                + " enum - inside a string concatenation as well - and never fails. The enum value"
                + " itself concatenated (\"text\" + value) or passed to a formatting or"
                + " string-building call reaches the platform as an Object - the compiler erases"
                + " its type from the call - so it is not visible and is not listed, nor is a"
                + " serializer that writes the name on its own; whether the value leaves the"
                + " process is not established either.");
  }

  /**
   * DCA-HEX-021. An outgoing adapter stores and loads what an aggregate holds; it does not change
   * it. A state change is recognised on the called method: a non-static method that returns void,
   * or one that sets a field of its own class. A write past the aggregate, straight to storage, is
   * not a call and is not seen.
   */
  public DcaRule outgoingAdaptersDoNotChangeAggregates() {
    return DcaRule.check(
            "DCA-HEX-021",
            "Outgoing adapters must not call state-changing methods of aggregate roots",
            "An aggregate's state changes through its own methods, each with its guard and its"
                + " event, and the application decides when one runs. An outgoing adapter that"
                + " calls one changes the aggregate on a path no use case owns, outside the"
                + " transaction the use case draws and without the events it publishes. The"
                + " adapter stores and loads what the aggregate holds",
            arch -> {
              DescribedPredicate<JavaClass> aggregateRoot =
                  arch.layout().markers().is("aggregateRoot");
              if (arch.classes().stream().noneMatch(aggregateRoot)) {
                return;
              }
              String marker = arch.layout().markers().aggregateRoot();
              String vocabulary =
                  marker.contains(".") ? marker.substring(0, marker.lastIndexOf('.')) : "";
              DescribedPredicate<JavaClass> outgoing = arch.inOutgoingAdapter();
              java.util.Set<String> violations = new java.util.TreeSet<>();
              for (JavaClass adapter : arch.classes()) {
                if (!outgoing.test(adapter)) {
                  continue;
                }
                for (JavaMethodCall call : adapter.getMethodCallsFromSelf()) {
                  if (call.getOrigin().getName().equals("$deserializeLambda$")
                      || !aggregateRoot.test(call.getTargetOwner())) {
                    continue;
                  }
                  String change = stateChangeOf(call, vocabulary);
                  if (change != null) {
                    violations.add(
                        call.getOrigin().getFullName()
                            + " calls "
                            + call.getTargetOwner().getSimpleName()
                            + "."
                            + call.getName()
                            + "(), which "
                            + change);
                  }
                }
              }
              if (!violations.isEmpty()) {
                throw new DcaRuleViolation(
                    "Outgoing adapters must not call state-changing methods of aggregate roots."
                        + " Fix: let a use case load the aggregate, call the method and save it;"
                        + " the adapter only stores what the aggregate holds.",
                    new ArrayList<>(violations));
              }
            })
        .experimental()
        .selecting(
            "Every class in <module>.adapter.outgoing.. of every module root, with the classes"
                + " nested in it, and the method calls they make on a type carrying the"
                + " aggregate-root role. A project without a type carrying the aggregate-root role"
                + " selects nothing.")
        .checking(
            "No code unit calls a method of a type carrying the aggregate-root role that changes"
                + " its state - a non-static method that returns void, or one that sets a field of"
                + " its own class; the called method is read where it is declared, methods"
                + " inherited from the root's superclasses included. Static methods - factories,"
                + " reconstitution - and methods that return a value without setting a field are"
                + " queries and pass. A method declared by a type in the package of the"
                + " aggregate-root role's own marker - the vocabulary's base, such as its"
                + " domain-event bookkeeping that a publisher clears after publishing - is not the"
                + " aggregate's behaviour and passes. A change made by writing to storage directly, past the"
                + " aggregate, is not a call and is not seen. An empty selection passes.",
            "let a use case load the aggregate, call the method and save it; the adapter only"
                + " stores what the aggregate holds");
  }

  /**
   * How the called method changes the aggregate, worded for the violation, or {@code null} for a
   * query. A method of the vocabulary's own base - declared in the package of the aggregate-root
   * role's marker, such as the domain-event bookkeeping - is none. A method that cannot be resolved
   * is judged by its return type alone.
   */
  private static String stateChangeOf(JavaMethodCall call, String vocabulary) {
    java.util.Optional<JavaMethod> resolved = call.getTarget().resolveMember();
    if (resolved.isPresent()) {
      JavaMethod method = resolved.get();
      if (method.getModifiers().contains(JavaModifier.STATIC)
          || method.getOwner().getPackageName().equals(vocabulary)) {
        return null;
      }
      if (method.getRawReturnType().getName().equals("void")) {
        return "returns void and changes its state";
      }
      JavaClass root = call.getTargetOwner();
      for (JavaFieldAccess access : method.getFieldAccesses()) {
        if (access.getAccessType() == JavaFieldAccess.AccessType.SET
            && root.isAssignableTo(access.getTargetOwner().getName())) {
          return "sets the field " + access.getName();
        }
      }
      return null;
    }
    return call.getTarget().getRawReturnType().getName().equals("void")
        ? "returns void and changes its state"
        : null;
  }

  /** The roles whose types are the domain's own concepts, the types a port's signatures name. */
  private static final List<String> DOMAIN_TYPE_ROLES =
      List.of("aggregateRoot", "owned", "entity", "value", "id", "domainEvent", "specification");

  /**
   * DCA-HEX-022. An output port serves one concept: its methods, linked by the domain types their
   * signatures share, form one connected group. Two groups that share no domain type are two
   * concepts behind one interface - the port is two ports.
   */
  public DcaRule outputPortsServeOneConcept() {
    return DcaRule.check(
            "DCA-HEX-022",
            "An output port that serves unrelated concepts is two ports",
            "An output port is one conversation the application holds with the outside - one"
                + " aggregate's persistence or one external capability. When its methods fall into"
                + " groups whose signatures share no domain type, the port serves unrelated"
                + " concepts: each group changes for its own concept, every adapter implements"
                + " both, and every caller depends on a concept it does not use. The size of the"
                + " port is not the signal; the concepts its signatures name are",
            arch -> {
              DescribedPredicate<JavaClass> outputPort = arch.layout().markers().is("outputPort");
              DescribedPredicate<JavaClass> domainType = domainType(arch);
              java.util.Set<String> vocabulary = vocabularyPackages(arch.layout().markers());
              List<String> violations = new ArrayList<>();
              arch.classes().stream()
                  .filter(c -> c.isInterface() && outputPort.test(c))
                  .filter(c -> !vocabulary.contains(c.getPackageName()))
                  .sorted(java.util.Comparator.comparing(JavaClass::getName))
                  .forEach(
                      port -> {
                        List<String> groups =
                            conceptGroups(
                                signatureTypes(
                                    port,
                                    domainType,
                                    arch.layout().markers().is("id"),
                                    vocabulary));
                        if (groups.size() > 1) {
                          violations.add(
                              port.getName()
                                  + " has "
                                  + groups.size()
                                  + " method groups that share no domain type: "
                                  + String.join("; ", groups));
                        }
                      });
              if (!violations.isEmpty()) {
                throw new DcaRuleViolation(
                    "An output port that serves unrelated concepts is two ports. Fix: split the"
                        + " port along the groups, one port per concept, each named for it.",
                    violations);
              }
            })
        .experimental()
        .selecting(
            "Every interface anywhere under scan assignable to the output-port role -"
                + " repositories, stores, gateways, event publishers and every other output port"
                + " alike - with its methods, inherited ones included, generic type parameters of"
                + " its supertypes resolved; static methods and the vocabulary's own interfaces"
                + " are not selected. The domain types of a method are the types its parameters"
                + " and its return type name, unwrapped from generic containers and arrays, that"
                + " sit in the domain layer or carry an aggregate-root, owned, entity, value, id,"
                + " domain-event or specification role; primitives, strings, JDK and framework"
                + " types and the vocabulary's own types are none.")
        .checking(
            "The methods of each port, linked when their signatures share a domain type, form at"
                + " most one connected group. A port with one method passes; a method whose"
                + " signature names no domain type is in no group, it neither links nor splits;"
                + " overloads naming the same type are linked; a parameterless method naming"
                + " identities only - the implementation's own identity - is in no group; a"
                + " first-class collection (a type whose fields hold exactly one other domain"
                + " type, in a collection or an array) names its element type too. Whether the one group is one"
                + " purpose, and whether the port mirrors one implementation, is not checked -"
                + " that is for the review.",
            "split the port along the groups, one port per concept, each named for it");
  }

  /**
   * DCA-HEX-023 (experimental). An output port is the domain's contract with the outside and speaks
   * the model: no signature of it names a type of the platform's file, path, stream, channel or
   * socket API, nor the platform's I/O failure.
   */
  public DcaRule outputPortsCarryNoMediumType() {
    return DcaRule.of(
            "DCA-HEX-023",
            "An output port carries no type of the medium it reaches",
            "A port is the domain's contract with the outside; it speaks the model - the"
                + " aggregate, its values, a read model. A port that hands over the medium - a"
                + " file, a path, a stream, a socket, the failure of reading one - leaves the"
                + " translation from the medium into the model to its caller, and the caller is"
                + " the application and in the end the domain: the adapter only moves bytes, the"
                + " format's grammar moves inward. The adapter behind the port reads the medium"
                + " and returns the model",
            arch -> {
              DescribedPredicate<JavaClass> outputPort = arch.layout().markers().is("outputPort");
              return classes()
                  .that(
                      DescribedPredicate.describe(
                          "are output port interfaces", c -> c.isInterface() && outputPort.test(c)))
                  .should(carryNoMediumType())
                  .allowEmptyShould(true);
            })
        .experimental()
        .selecting(
            "Every interface anywhere under scan assignable to the output-port role -"
                + " repositories, stores, gateways, event publishers and every other output port"
                + " alike - with its methods, inherited ones included, the type arguments it gives"
                + " its supertypes resolved; static methods and the methods of platform supertypes"
                + " (java..) are not selected. Of each method its parameter types, its return type"
                + " and the types of its throws clause are read, unwrapped from generic arguments,"
                + " bounds and arrays at any depth, so List<Path> and Optional<File> count.")
        .checking(
            "None of those types is a type of the platform's file, path, stream, channel or"
                + " socket API, nor the platform's I/O failure: java.io.File, any type in"
                + " java.nio.file.. or java.nio.channels.., a type assignable to java.io.InputStream,"
                + " java.io.OutputStream, java.io.Reader or java.io.Writer, a java.net type"
                + " assignable to Socket, ServerSocket, DatagramSocket or SocketAddress or named"
                + " Socket*, and a type assignable to java.io.IOException or"
                + " java.io.UncheckedIOException - declared in the throws clause or wrapped in the"
                + " return type. A port extending java.io.Closeable is not reported for its"
                + " inherited close(). The implementations of the ports are not selected; an"
                + " adapter reads and writes the medium freely. Each method that names such a type"
                + " is reported with the types it names. An empty selection passes.",
            "let the port take and return the model - the aggregate, its values or a read model -"
                + " and translate the medium in the adapter that implements it");
  }

  /** Each method of a port that names a medium type, with the medium types it names. */
  private static ArchCondition<JavaClass> carryNoMediumType() {
    return new ArchCondition<>("carry no type of the medium they reach") {
      @Override
      public void check(JavaClass port, ConditionEvents events) {
        involvedBySignature(port, true)
            .forEach(
                (method, involved) -> {
                  List<String> media =
                      involved.stream()
                          .filter(HexagonalRules::isMediumType)
                          .map(JavaClass::getName)
                          .distinct()
                          .sorted()
                          .toList();
                  if (!media.isEmpty()) {
                    events.add(
                        SimpleConditionEvent.violated(
                            port,
                            port.getName()
                                + "."
                                + method
                                + " carries "
                                + String.join(", ", media)
                                + " "
                                + port.getSourceCodeLocation()));
                  }
                });
      }
    };
  }

  private static final List<String> MEDIUM_SUPERTYPES =
      List.of(
          "java.io.InputStream",
          "java.io.OutputStream",
          "java.io.Reader",
          "java.io.Writer",
          "java.io.IOException",
          "java.io.UncheckedIOException");

  private static final List<String> SOCKET_SUPERTYPES =
      List.of(
          "java.net.Socket",
          "java.net.ServerSocket",
          "java.net.DatagramSocket",
          "java.net.SocketAddress");

  /** A type of the platform's file, path, stream, channel or socket API, or its I/O failure. */
  static boolean isMediumType(JavaClass type) {
    String name = type.getName();
    String pkg = type.getPackageName();
    if (name.equals("java.io.File")
        || inPackageOrBelow(pkg, "java.nio.file")
        || inPackageOrBelow(pkg, "java.nio.channels")) {
      return true;
    }
    if (MEDIUM_SUPERTYPES.stream().anyMatch(type::isAssignableTo)) {
      return true;
    }
    return pkg.equals("java.net")
        && (type.getSimpleName().startsWith("Socket")
            || SOCKET_SUPERTYPES.stream().anyMatch(type::isAssignableTo));
  }

  private static boolean inPackageOrBelow(String pkg, String root) {
    return pkg.equals(root) || pkg.startsWith(root + ".");
  }

  /** Types of the domain: in the domain layer or carrying one of its building-block roles. */
  private static DescribedPredicate<JavaClass> domainType(DcaArchitecture arch) {
    DescribedPredicate<JavaClass> inDomain = arch.inDomain();
    List<DescribedPredicate<JavaClass>> roles =
        DOMAIN_TYPE_ROLES.stream().map(r -> arch.layout().markers().is(r)).toList();
    java.util.Set<String> vocabulary = vocabularyPackages(arch.layout().markers());
    return DescribedPredicate.describe(
        "domain types",
        c ->
            !c.isPrimitive()
                && !c.isArray()
                && !vocabulary.contains(c.getPackageName())
                && !c.getName().startsWith("java.")
                && !c.getName().startsWith("javax.")
                && !c.getName().startsWith("jakarta.")
                && (inDomain.test(c) || roles.stream().anyMatch(r -> r.test(c))));
  }

  /** The packages of the vocabulary's marker types: its own generic types are no domain types. */
  private static java.util.Set<String> vocabularyPackages(DcaMarkers markers) {
    java.util.Set<String> packages = new java.util.TreeSet<>();
    for (String role : markers.roles().keySet()) {
      for (String type : markers.marker(role).valuesOf(DcaMarker.Kind.TYPE)) {
        if (type.contains(".")) {
          packages.add(type.substring(0, type.lastIndexOf('.')));
        }
      }
    }
    return packages;
  }

  /**
   * Each method of the port, worded with its parameter types, with the domain types its signature
   * names. Inherited methods are read with the type arguments the port gives its supertypes. A
   * parameterless accessor naming identities only - the implementation's own identity - names none;
   * a first-class collection names its element type beside itself.
   */
  private static java.util.Map<String, java.util.Set<String>> signatureTypes(
      JavaClass port,
      DescribedPredicate<JavaClass> domainType,
      DescribedPredicate<JavaClass> identity,
      java.util.Set<String> vocabulary) {
    java.util.Map<String, java.util.Set<String>> methods = new java.util.TreeMap<>();
    involvedBySignature(port)
        .forEach(
            (key, involved) -> {
              java.util.Set<JavaClass> domain = new java.util.LinkedHashSet<>();
              involved.stream().filter(domainType).forEach(domain::add);
              if (key.endsWith("()") && !domain.isEmpty() && domain.stream().allMatch(identity)) {
                domain.clear();
              }
              java.util.Set<JavaClass> elements = new java.util.LinkedHashSet<>();
              domain.forEach(d -> elementOf(d, domainType).ifPresent(elements::add));
              domain.addAll(elements);
              methods.put(
                  key,
                  domain.stream()
                      .map(JavaClass::getSimpleName)
                      .collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new)));
            });
    return methods;
  }

  /**
   * The element type of a first-class collection: a type whose instance fields name exactly one
   * other domain type, held in a collection or an array.
   */
  private static java.util.Optional<JavaClass> elementOf(
      JavaClass type, DescribedPredicate<JavaClass> domainType) {
    java.util.Set<JavaClass> named = new java.util.LinkedHashSet<>();
    boolean collection = false;
    for (com.tngtech.archunit.core.domain.JavaField field : type.getFields()) {
      if (field.getModifiers().contains(JavaModifier.STATIC)) {
        continue;
      }
      JavaClass raw = field.getRawType();
      java.util.Set<JavaClass> involved = new java.util.LinkedHashSet<>();
      involve(field.getType(), java.util.Map.of(), involved, 0);
      java.util.Set<JavaClass> domain = new java.util.LinkedHashSet<>();
      involved.stream().filter(domainType).filter(c -> !c.equals(type)).forEach(domain::add);
      if (!domain.isEmpty() && (raw.isArray() || raw.isAssignableTo(Iterable.class))) {
        collection = true;
      }
      named.addAll(domain);
    }
    return collection && named.size() == 1
        ? java.util.Optional.of(named.iterator().next())
        : java.util.Optional.empty();
  }

  /**
   * Each non-static method of an interface, inherited ones included, worded with its parameter
   * types, with the raw classes its parameter and return types name - unwrapped from generic
   * arguments and arrays, the type arguments the interface gives its supertypes resolved.
   */
  static java.util.Map<String, java.util.Set<JavaClass>> involvedBySignature(JavaClass port) {
    return involvedBySignature(port, false);
  }

  /**
   * As {@link #involvedBySignature(JavaClass)}; with {@code declaredFailures} the types of each
   * method's throws clause are named as well.
   */
  static java.util.Map<String, java.util.Set<JavaClass>> involvedBySignature(
      JavaClass port, boolean declaredFailures) {
    java.util.Map<String, java.util.Map<String, JavaType>> bindings = new java.util.HashMap<>();
    java.util.Deque<JavaClass> todo = new java.util.ArrayDeque<>(List.of(port));
    bindings.put(port.getName(), java.util.Map.of());
    java.util.Map<String, java.util.Set<JavaClass>> methods = new java.util.TreeMap<>();
    java.util.Set<String> seen = new java.util.HashSet<>();
    while (!todo.isEmpty()) {
      JavaClass type = todo.pop();
      if (!seen.add(type.getName()) || type.getName().startsWith("java.")) {
        continue;
      }
      java.util.Map<String, JavaType> own = bindings.get(type.getName());
      for (JavaType supertype : type.getInterfaces()) {
        JavaClass raw = supertype.toErasure();
        java.util.Map<String, JavaType> next = new java.util.HashMap<>();
        if (supertype instanceof JavaParameterizedType parameterized) {
          List<JavaType> arguments = parameterized.getActualTypeArguments();
          List<? extends JavaTypeVariable<?>> parameters = raw.getTypeParameters();
          for (int i = 0; i < Math.min(arguments.size(), parameters.size()); i++) {
            JavaType argument = arguments.get(i);
            if (argument instanceof JavaTypeVariable<?> variable
                && own.containsKey(variable.getName())) {
              argument = own.get(variable.getName());
            }
            next.put(parameters.get(i).getName(), argument);
          }
        }
        bindings.putIfAbsent(raw.getName(), next);
        todo.add(raw);
      }
      for (JavaMethod method : type.getMethods()) {
        if (method.getModifiers().contains(JavaModifier.STATIC)
            || method.getModifiers().contains(JavaModifier.SYNTHETIC)) {
          continue;
        }
        java.util.Set<JavaClass> involved = new java.util.LinkedHashSet<>();
        method.getParameterTypes().forEach(t -> involve(t, own, involved, 0));
        involve(method.getReturnType(), own, involved, 0);
        if (declaredFailures) {
          method.getThrowsClause().getTypes().forEach(t -> involve(t, own, involved, 0));
        }
        String key =
            method.getName()
                + "("
                + String.join(
                    ", ", method.getParameterTypes().stream().map(t -> simpleName(t, own)).toList())
                + ")";
        methods.computeIfAbsent(key, k -> new java.util.LinkedHashSet<>()).addAll(involved);
      }
    }
    return methods;
  }

  /** The raw classes a type names - itself, its type arguments, bounds and array components. */
  private static void involve(
      JavaType type,
      java.util.Map<String, JavaType> bindings,
      java.util.Set<JavaClass> into,
      int depth) {
    if (depth > 8) {
      return;
    }
    if (type instanceof JavaTypeVariable<?> variable) {
      JavaType bound = bindings.get(variable.getName());
      if (bound != null) {
        involve(bound, java.util.Map.of(), into, depth + 1);
      } else {
        variable.getUpperBounds().forEach(b -> involve(b, bindings, into, depth + 1));
      }
    } else if (type instanceof JavaParameterizedType parameterized) {
      into.add(parameterized.toErasure());
      parameterized.getActualTypeArguments().forEach(a -> involve(a, bindings, into, depth + 1));
    } else if (type instanceof JavaWildcardType wildcard) {
      wildcard.getUpperBounds().forEach(b -> involve(b, bindings, into, depth + 1));
      wildcard.getLowerBounds().forEach(b -> involve(b, bindings, into, depth + 1));
    } else if (type instanceof JavaGenericArrayType array) {
      involve(array.getComponentType(), bindings, into, depth + 1);
    } else if (type instanceof JavaClass javaClass) {
      into.add(javaClass.isArray() ? javaClass.getBaseComponentType() : javaClass);
    }
  }

  /** A parameter type's simple name, a bound type variable read as its argument. */
  private static String simpleName(JavaType type, java.util.Map<String, JavaType> bindings) {
    if (type instanceof JavaTypeVariable<?> variable && bindings.containsKey(variable.getName())) {
      return bindings.get(variable.getName()).toErasure().getSimpleName();
    }
    return type.toErasure().getSimpleName();
  }

  /**
   * The connected groups of the methods that name a domain type - two methods are linked when they
   * name one type - each worded with its methods and the types that hold it together, in a stable
   * order. Methods naming no domain type are in no group.
   */
  static List<String> conceptGroups(java.util.Map<String, java.util.Set<String>> typesOf) {
    java.util.Map<String, String> parent = new java.util.TreeMap<>();
    java.util.function.UnaryOperator<String> find =
        new java.util.function.UnaryOperator<>() {
          @Override
          public String apply(String m) {
            String p = parent.get(m);
            return p.equals(m) ? m : apply(p);
          }
        };
    java.util.Map<String, String> firstWith = new java.util.TreeMap<>();
    typesOf.forEach(
        (method, types) -> {
          if (types.isEmpty()) {
            return;
          }
          parent.putIfAbsent(method, method);
          for (String type : types) {
            String other = firstWith.putIfAbsent(type, method);
            if (other != null) {
              parent.put(find.apply(method), find.apply(other));
            }
          }
        });
    java.util.Map<String, java.util.Set<String>> methodsOf = new java.util.TreeMap<>();
    java.util.Map<String, java.util.Set<String>> typesOfGroup = new java.util.TreeMap<>();
    parent
        .keySet()
        .forEach(
            m -> {
              String root = find.apply(m);
              methodsOf.computeIfAbsent(root, k -> new java.util.TreeSet<>()).add(m);
              typesOfGroup
                  .computeIfAbsent(root, k -> new java.util.TreeSet<>())
                  .addAll(typesOf.get(m));
            });
    List<String> groups = new ArrayList<>();
    methodsOf.forEach(
        (root, methods) ->
            groups.add(
                "{"
                    + String.join(", ", methods)
                    + "} held by "
                    + String.join(", ", typesOfGroup.get(root))));
    groups.sort(null);
    return groups;
  }
}
