# Porting log

Append-only. One section per rule set: dropped rules, fixed defects, deviations from the Groovy source.

## Advanced

Source: `DddAdvancedPatternsArchUnitTest.groovy` → `AdvancedPatternRules` (`DCA-ADV-001` … `DCA-ADV-018`, 18 rules, none dropped).

- **Spring annotations by name.** `@Component`/`@Service`/`@EventListener` checks use `layout.frameworkAnnotations()` (`beAnnotatedWith(String)`); the library has no Spring dependency.
- **`..domain.service..` derived from the layout.** ADV-009 builds the package pattern from `layout.domainSubpackage()` instead of the literal `"..domain.service.."`.
- **`allowEmptyShould(true)` added to ADV-001 and ADV-009.** The Groovy features would fail on a code base without any domain event / domain service; a library rule must be a no-op there. Groovy features that already had it keep it.
- **Rationale for the three reflective checks (ADV-006/007/008).** The Groovy versions have no `.because()`; one *why* sentence was written for each. The original `AssertionError` header and per-class messages are kept verbatim in the check bodies.
- **Shims created here:** `org.springframework.stereotype.{Service,Component}` under `dca-archunit/src/test/java` (the test tree was empty when this port started; the Hexagonal port owns them — content is a trivial `@Retention(RUNTIME) @Target(TYPE)` annotation, safe to overwrite).

## Cycles

Source: `PackageCyclesArchUnitTest.groovy` → `rules/CycleRules.java` (DCA-CYC-001…004, `name()` = `"cycles"`).

- All four features ported 1:1 as `slices().matching(...).should().beFreeOfCycles()`; slice patterns built from `DcaLayout` (`basePackage`, `domainSubpackage`, `applicationSubpackage`, `adapterSubpackage`, `incomingSubpackage`/`outgoingSubpackage`) instead of the hard-coded `domain.model` / `application` / `adapter.outgoing` / `adapter.incoming` segments. The `.model` sub-segment of the domain slice stays literal (no layout knob exists for it, consistent with `DcaLayout.domainModelPattern()`).
- `.because()` texts kept verbatim as rationale.
- Fixtures `fixtures/cycles/{good,bad}` use two contexts (`alpha`, `beta`); *good* depends one-way alpha→beta per layer, *bad* has an alpha↔beta cycle in every one of the four layers. Every rule has a negative fixture (`NO_NEGATIVE_FIXTURE` is empty).

## ContextMapRenderer

Source: `ContextMapDocumentationTest.groovy` → `contextmap/ContextMapRenderer.java` (opt-in renderer, **not** a `DcaRule`).

- API: `ContextMapRenderer.of(DcaArchitecture)`, options `includeExternalSystems(boolean)` (default true), `includePlanned(boolean)` (default true), `withMermaid(boolean)` (default true), `withTitle(String)` (default `"Context Map"`); terminals `String render()` and `void writeTo(Path)` (creates parent dirs, overwrites, `UncheckedIOException` on failure).
- The stale-file assertion of the Groovy test (regenerate + fail when changed) is *not* part of the library — a consuming project writes that two-line test itself around `render()`/`writeTo()`.
- Markdown structure and wording are those of the Groovy renderer (contexts table, Mermaid `graph LR`, upstream table, external systems, partnerships, legend). Changed: the generated-from note now names `ContextMapRenderer` and says "regenerate and commit" instead of `./gradlew test-architecture`; the sentence "Non-context modules (e.g. backoffice) …" lost the sample-specific example. The committed `dca-ecommerce-sample-java/docs/context-map.md` is an older hand-written format and was *not* used as the template — the Groovy renderer's output is.
- `includePlanned(false)` drops PLANNED `@Upstream` and `@ExternalUpstream` declarations from tables and diagram; `includeExternalSystems(false)` drops the external-systems section and nodes/edges; `withMermaid(false)` drops the diagram section incl. legend.
- Published-interface detection (`api`/`events` badge) still requires `@NamedInterface` **only when** `org.springframework.modulith.NamedInterface` is on the classpath (loaded reflectively, `value()`/`name()` read via reflection); otherwise class presence in `<ctx>.api`/`<ctx>.events` suffices. No Spring dependency added.
- Fixture `fixtures/contextmaprender/` (catalog, cart, shipping) covers `@Upstream` (API+EVENTS, PLANNED), `@ExternalUpstream` (OUTBOUND/REST), symmetric `@Partnership`, and an `api` package. No framework shims created or needed.

## Hexagonal

- Source: `HexagonalArchitectureArchUnitTest.groovy` → `HexagonalRules` (`DCA-HEX-001`…`010`), all ten features ported, none dropped.
- `.because()` texts that named the sample's marker package (`sharedkernel.marker.port.out`) now say `port.out` — the markers come from dca-building-blocks.
- `DCA-HEX-008` (`*Repository` classes reside in outgoing adapter) gained `allowEmptyShould(true)` so it does not error on a code base without repository implementations yet.
- `DCA-HEX-009` gained `allowEmptyShould(true)` for the same reason (no `application.shared` interfaces yet).
- The `..adapter.incoming.event..` exception pattern is derived from the layout (`adapterSubpackage`/`incomingSubpackage`) instead of hard-coded.
- Fixtures: one shared tree `fixtures/hexagonal/{good,bad}` is used by `HexagonalRulesTest`, `LayeredRulesTest` and `OnionRulesTest` (the three sets check the same dependency directions; the `bad` tree carries one violation per rule of all three sets). No `fixtures/layered` or `fixtures/onion` directories exist.
- Shims created (test-only, by-name mirrors): `org.springframework.stereotype.{Service,Component,Controller}`, `org.springframework.web.bind.annotation.RestController`, `org.springframework.transaction.annotation.Transactional`, `org.springframework.context.event.EventListener`, `org.springframework.modulith.ApplicationModule`.

## Layered

- Source: `LayeredArchitectureArchUnitTest.groovy` → `LayeredRules` (`DCA-LAY-001`…`005`).
- `DCA-LAY-001` was `true`-only in the source (ArchUnit `layeredArchitecture()` contradicts Ports & Adapters); kept as `Diagnostic:` no-op rule, no negative fixture.
- `DCA-LAY-004`: `@Transactional` matched by name via `layout.frameworkAnnotations().transactional()`; the outgoing-adapter pattern is derived from the layout instead of the literal `..adapter.outgoing..`.
- `DCA-LAY-005`: scoped to `DcaLayout.BUILDING_BLOCKS_PORT_OUT_PACKAGE` instead of the sample's `sharedkernel.marker.port.out`. No negative fixture — the markers are library code and not part of the fixture import (rule is vacuous there, `allowEmptyShould(true)`).

## Onion

- Source: `OnionArchitectureArchUnitTest.groovy` → `OnionRules` (`DCA-ONI-001`…`003`).
- `DCA-ONI-002` used its own `ClassFileImporter` in the source; it now runs on `arch.classes()` like every other rule. Allowed marker packages are `BUILDING_BLOCKS_TACTICAL_PACKAGE` and `BUILDING_BLOCKS_PORT_OUT_PACKAGE`; third-party allow-list comes from `layout.thirdPartyPackagesAllowedInDomain()`.
- `DCA-ONI-003`: `@Component`/`@Service` matched by name via `FrameworkAnnotations`; JPA names stay literal as in the source.

## Tactical

Source: `DddTacticalPatternsArchUnitTest.groovy` → `TacticalPatternRules` (22 rules, DCA-TAC-001 … DCA-TAC-022). No rule dropped.

Fixed defects (from the sample's `TODO.md`):

- **DCA-TAC-006** "Domain model classes must not have public setter methods" now iterates `getAllMethods()` (was `getMethods()`), so setters inherited from a superclass are caught — same as the Value Object setter rule. Negative fixture: `bad/…/Shipment extends TrackedEntity`, where only the superclass declares `setNote`.
- **DCA-TAC-016** "Repositories must only exist for Aggregate Roots" resolves the aggregate by simple name **within the repository's own bounded context** (`arch.rootContextPackage(...)` of repository and candidate must match) instead of the first class with that simple name anywhere. A repository whose name cannot be resolved to any class in its context is now a **violation** (was silently accepted). Negative fixtures: `ShipmentRepository` (resolves to an Entity) and `PhantomRepository` (unresolvable).
- **DCA-TAC-022** "Enriched Domain Models must be Value Object records" additionally requires `beAssignableTo(Value.class)`; the `.because()` text already promised this. Negative fixture: `EnrichedOrder` is a record but not a `Value`.

Deviations:

- DCA-TAC-022 gained `allowEmptyShould(true)` (the Groovy rule failed on code bases without any `Enriched*` class — unsuitable for a library).
- Rationales for the custom-check rules (which have no `.because()` in Groovy) are one-sentence "why" texts; the original `AssertionError` message headers are kept verbatim as the violation message.
- DCA-TAC-021 keeps its original full message including the "Fix:" hint.
- No framework annotation shims needed — tactical rules match markers only.

## Naming

Source: `NamingConventionsArchUnitTest.groovy` → `NamingRules` (DCA-NAM-001…011), all 11 features ported 1:1.

- `UseCase`/`Resource` suffixes come from `layout.useCaseSuffix()` / `layout.restControllerSuffix()`; the titles of NAM-001 and NAM-006 embed the configured suffix (identical to the Groovy title for the default layout).
- `@Service`, `@Controller`, `@RestController` matched by name via `layout.frameworkAnnotations()`.
- NAM-006 (REST controllers) and NAM-011 (ViewModels) had no `allowEmptyShould(true)` in Groovy; added, because a library rule must not fail on projects without REST controllers or view models.
- NAM-009 (technical bucket packages): the Groovy `noClasses()` ran over all imported classes; the port restricts `that()` to `basePackage..` so the rule cannot trip over third-party classes resolved from the classpath.
- NAM-011 hard-coded `..adapter.incoming.web..`; the port builds `base.*.<adapter>.<incoming>.web..` from the layout (the `web` segment stays fixed — there is no layout setting for it).

## UseCase

Source: `UseCasePatternsArchUnitTest.groovy` → `UseCaseRules` (DCA-USE-001…011), all 11 features ported 1:1.

- USE-001 checks `DcaLayout.BUILDING_BLOCKS_PORT_IN_PACKAGE` instead of the sample's `sharedkernel.marker.port.in`; title adjusted accordingly ("…must be in the building-blocks port in package").
- USE-006 uses `dev.domaincentric.dca.buildingblocks.ddd.tactical.Value` for the "domain Value Objects named *Result are allowed" exemption.
- USE-009 (publish after save) matches `Repository`/`DomainEventPublisher` from the building blocks; logic unchanged.
- USE-010 (no DTOs in domain) had no `allowEmptyShould(true)` in Groovy; added for symmetry with USE-011 and so the rule set works on code bases with an as yet empty domain layer.
- **USE-012 (added 2026-08-30, not from the Groovy source):** use cases that call the `DomainEventPublisher` must carry `@Transactional` (class or method, meta-annotations included). Spring skips `@TransactionalEventListener`/`@ApplicationModuleListener` silently when no transaction is active and Modulith registers publications in the publishing transaction — a non-transactional publishing use case succeeds while the other contexts never hear of it. Annotation name from `FrameworkAnnotations.transactional()`. Negative fixture: the Bad `PlaceOrderUseCase`; the Good one gained `@Transactional`.
- **USE-012 relaxed / USE-013 added (2026-08-30; `UnitOfWork` renamed to `TransactionBoundary` and moved to `buildingblocks.application` the same day — a transaction boundary is execution semantics, not an output port):** USE-012 accepts an explicit `TransactionBoundary.inTransaction(...)` as the boundary, not only `@Transactional`. USE-013: a `@Transactional` use case (class or method) must not call an output port that may leave the process — any `OutputPort` that is not `Repository`, `Store`, `DomainEventPublisher` or `IntegrationEventPublisher` (`TransactionBoundary` itself is not an output port). Motivation: a remote call inside the transaction holds the connection for the round trip (pool exhaustion) and a rollback cannot undo the remote effect. Use cases with remote reads draw the boundary by hand: remote read → `transactionBoundary.inTransaction(load, mutate, save, publish)`. Inside `run` the rule cannot see the lambda boundary, so it only checks annotated use cases. Fixtures: Good `ShipOrderUseCase` (TransactionBoundary + `CarrierPort` outside), Bad `ShipOrderUseCase` (`@Transactional` + `CarrierPort`).
- Every rule has a negative fixture (`NO_NEGATIVE_FIXTURE` is empty for both sets).
- No files created outside the assigned set; the Spring annotation shims under `src/test/java/org/springframework/**` already existed (Hexagonal agent) and were reused.

## Strategic

Source: `DddStrategicPatternsArchUnitTest.groovy` → `StrategicPatternRules` (`DCA-STR-001`…`010`).

- **Allow-lists dropped as configuration.** `ALLOWED_CROSS_CONTEXT_DEPENDENCIES` and
  `ALLOWED_ADAPTER_CROSS_CONTEXT_ACCESS` were both empty in the source; the port has no
  exception mechanism (STR-003, STR-006). Titles keep the "(except allowed …)" wording because
  they are catalog keys.
- **STR-001 (Diagnostic)** prints contexts and shared kernel only; the Groovy asserts
  `contexts.size() >= 1 && sharedKernel != null` were dropped so the diagnostic never fails.
- **STR-002** is skipped silently when no `@SharedKernel` package exists (Groovy would have
  produced a `null..` pattern).
- **STR-005 / STR-007** derive `..adapter.incoming.openhost..` / `..adapter.outgoing.event..` from
  `DcaLayout` sub-package names; `..api..` and `..events..` stay literal (published-interface
  convention, not a layout setting). Rationale texts drop the "Spring Modulith @NamedInterface"
  mention in favour of "published named interface" — the library is framework-agnostic.
  *Revised 2026-09-03 (WP-21):* `api`/`events` are layout settings now (`DcaLayout.apiSubpackage()`,
  `eventsSubpackage()`), and STR-005 accepts `api/` or **any** sub-package of the incoming adapter —
  an Open Host Service is a relationship pattern, not a folder; `openhost/` is no longer special.
- **STR-010** ("Event Listeners consuming integration events should use Anti-Corruption Layer")
  was `true`-only in the source and stays a never-failing rule without a `Diagnostic:` prefix
  (title verbatim). No negative fixture (STR-001, STR-010).

## ContextMap

Source: `ContextMapArchUnitTest.groovy` → `ContextMapRules` (`DCA-MAP-001`…`013`).

- **MAP-006 (Modulith agreement)** has no Spring dependency: the annotation type is loaded by the
  name in `FrameworkAnnotations.applicationModule()` and `allowedDependencies()` is read via
  reflection. Skipped silently when the name is not configured, the class is not on the class
  path, or the attribute is missing. Semantics unchanged from the source: PLANNED edges also
  have to appear in `allowedDependencies` (both sides describe the same edges).
- **MAP-007 / MAP-008 / MAP-009** skip `@Upstream` declarations whose `context` does not resolve
  to a discovered bounded context; the Groovy code would have built a `null.api..` pattern.
  Dangling references are reported by MAP-004 alone.
- Adapter patterns in MAP-008 / MAP-010 come from `DcaLayout` (`incoming`/`outgoing`
  sub-packages) instead of the literal `adapter.outgoing..` / `adapter.incoming..`.
- **MAP-013 (Diagnostic)** prints the declared map and never fails (source asserted
  `contexts.size() >= 1`). No negative fixture.
- Fixtures use the shim `org.springframework.modulith.ApplicationModule` created by the
  Hexagonal port (not created here).

## Post-port changes

Changes made after the Groovy → Java port, where the ported behaviour itself was revised. Kept here
because the port notes above describe the *old* selection mechanism in several places.

### Context discovery and module discovery (2026-09-02, planning WP-18)

The ported rules selected their classes through `DcaLayout`'s wildcard patterns (`base.*.domain..`),
which is what the Groovy source did. `*` is exactly one segment, so those patterns only ever matched
a bounded context that was a direct child of the base package — a grouped (`base.sales.order`),
nested (`base.contexts.todo`) or flat (context = base package) layout matched no layer rule at all
and passed for lack of subjects.

Two concepts are now separate, and the port notes should be read with that in mind:

- **Bounded context** — declared with `@BoundedContext`, found by walking up from a class's package
  (`DcaArchitecture.rootContextPackage`), at any depth. Drives the strategic and context-map rules.
  Identified by its name relative to the base package (`contextName`), matching Spring Modulith's
  own derivation.
- **Module root** — structural: the shortest package prefix whose remainder starts with a layer
  segment (`DcaArchitecture.moduleRoots()`). Drives the layer, hexagonal, onion, naming, tactical and
  use-case rules, which is why a module that is deliberately not a bounded context stays governed.

The isolation rules (`DCA-STR-003`, `-004`, `-006`, `DCA-HEX-007`) select over module roots as well
(`isolatedModuleRoots()` — every module root except the shared kernel), on the source and on the
target side, with the target's `api`/`events` packages as the only allowed dependency for adapters
(2026-09-03, planning WP-21). So a module needs no declaration of any kind to be governed and
protected; `@BoundedContext` decides context-map membership only. A rule `DCA-LAY-006` demanding such
a declaration existed briefly during WP-18 and was dropped before release — the id is free. The four
rules also collect their per-module violations and throw once, instead of stopping at the first
module (the Groovy originals, one ArchUnit rule per context, had the same first-failure behaviour).

### Features within a bounded context (2026-09-06, planning WP-23)

Two rules that did not exist in the Groovy source, added to the Java library first and ported to .NET
with the same ids, titles and rationales: `DCA-USE-014` (one consistent use-case package depth per
module — `application.<usecase>` or `application.<feature>.<usecase>`) and `DCA-CYC-005` (no cycles
between the immediate child packages of a module's application package, `shared` excepted). Both
select through `moduleRootOf(...)`, so they hold at any module depth. The compatibility fixture
`fixtures.features.compat` runs the whole catalog against a feature-grouped context and is the guard
that no selector regresses to a direct-child assumption. Rule count 110 → 112.

### Shaping the result (2026-09-06, planning WP-24)

Two rules without a Groovy ancestor, added to the Java library first: `DCA-USE-015` (use case
result models must not expose aggregate roots or entities — a transitive field walk through
generic type arguments, nested records and part records anywhere in the application layer
(`application.shared` included), every offending path in
one violation) and `DCA-HEX-012` (incoming adapters must not depend on domain services — event
consumers included, outgoing adapters deliberately outside the selection, because repositories
reconstitute domain objects while implementing output ports). Both are marker-based
(`AggregateRoot`, `Entity`, `DomainService`) and hold at any module depth. Fixtures:
`fixtures.usecase.{good,bad}.order.application.{getorder,listorders}` and a `PricingPolicy`
domain service in `fixtures.hexagonal`. Rule count 112 → 114.

### Empty selections in a greenfield project (2026-09-06, planning WP-06)

Bootstrapping a fresh project through `/dca-bootstrap` (one context, model plus use case, no adapter
yet) surfaced five rules that still relied on ArchUnit's fail-on-empty default: `DCA-HEX-002/004/005/006`
and `DCA-LAY-003`. All five now carry `allowEmptyShould(true)`; `GreenfieldTest` keeps the whole
catalog green against `fixtures.layout.greenfield`. The .NET library passes every empty selection by
construction (`DcaRule.Of`), so nothing changes there. Rule count unchanged (114).

### Review follow-up: complete violation collection, per-method transactions (2026-09-06)

A package review of the checkout at `4a882bd` found ten enforcement defects and three tooling gaps;
`notes/dca-java-review-2026-09-06.md` in the meta-repository carries the dispositions. What changed in
the library, in the order the rules see it:

- Every rule that checks several things collects first and throws once (`CollectedViolations`, now an
  accumulator with `require`/`add`/`addAll`): the twelve context-map rules, `DCA-STR-002`, `DCA-LAY-004`.
  Tolerating one violation cannot pass the rest any more.
- `DCA-USE-009/-012/-013` reason per method along the class-internal call graph (`IntraClassCalls`).
  Documented limit: lambda bodies are attributed to the enclosing method by ArchUnit, so placement
  inside `inTransaction(...)` is not provable statically.
- One type traversal (`TypeInspection.involvedTypes` = ArchUnit's `getAllInvolvedRawTypes()`) for
  `DCA-TAC-003/-007/-008/-017` and `DCA-USE-015`; `DCA-USE-015` walks inherited instance fields and
  reports every path; `DCA-TAC-012` requires `equals(Object)`/`hashCode()` exactly.
- Package selection: infrastructure = global package + every isolated module's `infrastructure` package,
  exact segment boundary (shared kernel excluded — its `infrastructure` is shared support, which the
  reference implementation's `@AsyncInitialize` relies on); `DCA-NAM-011` from module roots; `DCA-MAP-001`
  over every package below the base package.
- `.ignore` values are one regex; indexed keys for several. Node ids via `Locale.ROOT`, one function.
- .NET twin: the same fixes where the defect existed there — `MAP-001` nested namespaces, `USE-015`
  inherited members and per-path reporting, `NAM-011` from module roots, per-module infrastructure,
  indexed `.ignore` keys, `USE-009` rationale. The .NET context-map rules already collected, normalised
  with the invariant culture and matched `Equals(object)` exactly. `USE-012/-013` stay n/a there.

Rule count unchanged (114). Self-tests 319 → 356 (Java, plus 7 in dca-building-blocks) and 326 → 336 (.NET).

### Recheck follow-up: generic inheritance, own-type containers, directed call paths (2026-09-07)

An independent recheck of the review follow-up (`notes/dca-java-recheck-2026-09-07.md` in the
meta-repository) found four remaining defects; all four are fixed the same day, within the abstractions the
follow-up introduced:

- `TypeInspection.involvedTypes(JavaField, JavaClass)` reads an inherited field in the inspected class's
  context — the type arguments of every superclass on the way to the field's owner are substituted, through
  any number of levels and inside containers (`Intermediate<U> extends Base<List<U>>`). One traversal
  (`collect`) serves both the field form and the plain `JavaType` form; `getAllInvolvedRawTypes()` remains
  the leaf. `DCA-TAC-003/-007/-008` and `DCA-USE-015` use the field form.
- `DCA-TAC-003` tolerates exactly the direct field of the own type again (`isSelfReference`); a container
  of the own type is reported, as `List<Order>` was before the traversal refactor — and now also
  `Optional<Order>`, `Order[]`, `Map<String, Order>`, nested lists.
- `IntraClassCalls` lost `connectedTo` (undirected) and gained `reachableFrom`, `entryPointsOf` and
  `reachableThrough(start, predicate)`. `DCA-USE-009` judges every entry path to a saving method;
  `DCA-USE-012` every entry path to a publishing method. Messages name the path (`execute`,
  `executeQuietly (via persist)`). A second recheck the same day (`notes/dca-java-recheck-2-2026-09-07.md`)
  tightened both: an entry point is any unit callable from outside the class (non-private, non-synthetic) or
  one nothing in the class calls — a public method called by a publishing wrapper stays a path of its own;
  and `DCA-USE-012` searches for an *uncovered route* (`reachableThrough` over units without annotation or
  boundary) instead of asking whether *some* unit on *some* route is covered — a boundary on one route to a
  publisher no longer covers a second route. Fixtures `directentry`, `publicwrapper`, `mixeddiamond`,
  `covereddiamond`.
- The lambda-placement limit was re-verified against ArchUnit 1.5.0: `JavaClass.getCodeUnits()` holds no
  `lambda$…` unit, the lambda's calls carry the enclosing method as origin (line numbers only). It stays a
  documented limit; no bytecode analyser was built.

.NET twin: `IntraClassCalls` ported over the runtime type's IL (async state machines and lambda hosts
are units of the graph, joined to their declaring method), `DCA-USE-009` per entry path with the same
fixtures; `DCA-USE-015` already substituted generic bases through reflection; `DCA-TAC-003` already
rejected the own-type list and gained arrays and generic-base members alongside. Rule count unchanged
(114). Self-tests 356 → 367 (Java).

## Rule descriptions (all sets, 2026-09-07)

Every rule gained `selecting(...)` / `checking(...)` texts (mandatory, see `PORTING.md`). Writing them against the
code surfaced no defect in the rules themselves, but it made three asymmetries explicit that the texts now state
rather than hide: `DCA-NAM-005` and `DCA-HEX-003` test the literal suffix `Controller` while `DCA-NAM-006`
reads the configured REST-controller suffix; `DCA-USE-009` accepts only `publishAndClearEvents`, not
`publish(event)` + `clearDomainEvents()`; `DCA-USE-013` never reports a use case without the configured
`@Transactional`, however it draws its boundary.

## Parity with the .NET port (WP-26 Part B, 2026-09-08)

Two rules moved towards the .NET reading: `DCA-ADV-012`/`DCA-ADV-016` check inherited fields
(`haveOnlyFinalFieldsIncludingInherited()` over `getAllFields()`, `Object`'s excluded); `DCA-NAM-010` adds
`Implementation`. Everything else in `TODO.md` #47 was either fixed on the .NET side or recorded as a deliberate
difference.


## Framework-neutral vocabulary (WP-30, 2026-09-09)

`FrameworkAnnotations` moved from Spring stereotype names (`service`, `component`, `controller`, …, one FQN each) to
*roles* holding lists of FQNs — `injectable`, `webController`, `restController`, `transactional`, `eventListener`,
`moduleDeclaration`, `publishedInterface`, `persistenceEntity` — with presets `spring()` (default), `jakarta()`,
`quarkus()`, `micronaut()`, `none()`. `AnnotationRoles` (rules package) turns a role into ArchUnit predicates and
conditions; an empty role matches nothing, so a rule that forbids it has nothing to forbid and a rule that requires it
selects nothing. Nine rule texts lost their Spring vocabulary (`DCA-ONI-003`, `DCA-MAP-006`, `DCA-ADV-004/011/015/018`,
`DCA-USE-012/013`, `DCA-NAM-002`; `DCA-NAM-005/006` and `DCA-LAY-004` followed), `DCA-ONI-003` reads JPA's
`@Entity`/`@Table` from the `persistenceEntity` role instead of hard-coding them, the renderer reads
`@NamedInterface` from `publishedInterface`. Fixtures `fixtures/frameworks/{jakarta,micronaut,none,bad}` with
name-only shims under `jakarta.*` and `io.micronaut.*`; the full catalog runs green per preset, and the `bad` tree
proves that only the matching preset sees CDI/JPA/JAX-RS violations. `FrameworkNeutralityTest` guards rule texts and
the building-block javadoc against framework and shop vocabulary outside example sentences (the javadoc lost eleven
Spring mentions and three shop examples in prose). Rule count unchanged (114); self-tests 367 → 391.

.NET twin: `FrameworkTypes` gained `Name`, `None()` and `IsSet`; `HexagonalRules.IsController`,
`NamingRules.IsMvcController/IsApiController` and `DCA-LAY-004` treat an empty role as "matches nothing". The four
`NotApplicable` reasons and the XML docs no longer name Spring; `FrameworkNeutralityTests` runs the same guard over
rule texts, n/a reasons and the building-block XML docs. No second .NET web-framework preset — nothing worth one today
(`planning/porting-status.md`).

## Preset SPI and class-path detection (WP-31, 2026-09-09)

`FrameworkAnnotationsProvider` (SPI, `ServiceLoader`) with the five built-ins as providers in
`BuiltInFrameworkAnnotations`; each probes one class file with `getResource` and carries a priority (quarkus 20,
micronaut 20, spring 10, jakarta 5, none never). `FrameworkAnnotations.detect(ClassLoader)` (cached per loader,
`Detection` record with `describe()`), `preset(name)`, `providers(loader)`. `DcaLayout.forBasePackage` detects;
`FrameworkAnnotationsOrigin` (`DETECTED`/`DEFAULT`/`CONFIGURED`/`EXPLICIT`) and `frameworkAnnotationsReport()` feed
the report node and `toString()`; `withFrameworkPreset(name)` selects by name. `DcaArchitectureTest.effectiveLayout()`
applies `dca.framework=<name>` from `dca-archunit.properties` unless the layout is explicit. Tests simulate class
paths with a loader that answers `getResource` for chosen class files (`FrameworkDetectionTest`); a test-only
third-party provider (`AcmePlatformAnnotations`, registered from `src/test/resources`) proves the round trip. The
library's own test class path carries only name-only shims, so its fixtures resolve to `spring (default)` — behaviour
unchanged. Self-tests 391 → 398. .NET: no discovery — one web framework; `FrameworkTypes.Name` keeps the shape ready.

Review follow-up (same day): equal-priority detection is undecided (falls back to `spring (default; undecided: …)`);
`DCA-MAP-006` and the renderer read every configured, loadable module/published-interface annotation a package carries
(second-module-system fixture `frameworks/modules`, shims `org.example.modules.*`); the deprecated `of(...)` keeps
`@NamedInterface`; the catalog generator embeds `AnnotationRoles`. Self-tests 398 → 403.

## 2026-09-09 — WP-32 rule contracts

Immutable shape is shallow and includes inherited instance state and setter methods on
classes and records; .NET includes structs. USE-004/005/007, ADV-001 and STR-008 share
this predicate. TAC-003/007/008 include same-type and marker-interface references and
walk generic wrappers. HEX-003 uses configured controller roles or suffixes. .NET
TAC-010 includes record classes and structs, TAC-012 checks plain-struct equality,
NET-004 requires readonly struct values, NET-005 checks readonly identifiers, and
USE-015 selects struct results. No marker or rule id added. Generated texts follow
in the WP-37 batch; no release.

## 2026-09-09 — WP-33 conventions

NAM-010 allows Manager; USE-008 allows all adapters; TAC-014/019 allow application-local
ports; TAC-021 allows lookup by key. OperationContainers is copied immutably through
layout overrides and normalizes USE-014 marker-or-suffix selection. TAC-005 inspects
constructor callers, including record constructors: own-domain aggregate/entity/factory
or the entity itself allowed; application, adapter and foreign-context callers rejected.
Other aggregates in the same context remain the documented static-analysis limit.
Store marker documentation follows lifecycle semantics. No new marker or rule id.
TAC-022 retirement and generated catalogs follow in WP-37.

- 2026-09-09 WP-34 (unreleased): NAM-002 Java diagnostic never fails (.NET n/a); HEX-005 permits own/global infrastructure; ONI-003 and ADV-004/011/015/018 share exclusive role-by-target metadata checks. Java gains injectionSite/persistenceMapping presets and composed detection; .NET gains attribute namespaces and base-attribute detection, replacing the allow-list. No wiring guarantee; no new marker. Shared catalog regeneration pending WP-37.

- 2026-09-09 WP-35 (unreleased): shared new IDs USE-016 (operation invocation, including helpers) and USE-017 (effective public input-port surface); CYC-005 slices operations inside features, respecting containers; MAP-008 requires per-interaction translation evidence without package exclusivity. NET-003 uses the generic interface map (inherited/explicit valid). No coordination marker; anchored caller-side ignore is the explicit exception. Counts await the shared regeneration.

2026-09-09 WP-36: USE-012 ported with explicit-boundary and configurable transactional-attribute evidence; USE-013 stays n/a (runtime containment/remote calls need review). USE-009 conservative event-free exemption; STR-007 events-only, ADV-006/007 schema-name heuristic, HEX-006/007 wording synchronized. Minimal query/event-free/explicit consumers in both libraries, declarative consumer Java only.

## Catalog kinds and retired identities (2026-09-09)

Catalog entries distinguish enforced rules from informational diagnostics: LAY-001, STR-001, STR-010, MAP-013,
and Java NAM-002. Test runners and generated catalogs report both counts separately. Informational entries do
not prove architectural correctness or runtime wiring. `kind()` / `Kind` is explicit metadata, independent of severity.

Retired ids are never reused: MAP-003 delegates normalized-name collision handling to the context-map renderer;
ADV-003 is covered by ADV-001's immutable-shape check; TAC-022 is covered by TAC-008..012 for value models,
with enrichment guidance in the guide/catalog. `DcaRules.retired()` / `Retired()` retain reason, replacement and
version. Properties exclusions/severity settings and programmatic exclusions using these ids keep loading and
are reported as retired, one notice per referenced id with reason and replacement (Java `DcaRuleSelection.retirementNotices()`, .NET `DcaRuleSelection.RetiredReferences` — both runners print one line per referenced id). Selecting a retired id (`onlyIds`/`OnlyIds`, `dca.rules.ids`) fails in both libraries. Unknown ids still fail. The change is intentional in unreleased 0.4.0 for 0.3.0 consumers.

USE-001 retains consumer redeclaration coverage; LAY-005 checks imported consumer implementations in the reserved
building-blocks output-port namespace/package. An imported original interface passes. Name-discovery rules remain:
unmarked types would otherwise evade marker-only selection. Current counts come from generated `rules.json`,
including status and the separate retirement registry, rather than a hard-coded expected total.

## WP-39 parity update (2026-09-09)

Java building-blocks 0.2.0 makes event registration protected, matching the existing .NET visibility.
Factories delegate to aggregate creation. Both samples use Price, the six-field product-created v1 notification, ISO
money bounds/rounding, snapshot checkout and supplied-fact domain services. Role snapshots and invalid default quantities
are guarded. The independent shared specification has 45 vectors; final gate results are recorded in WP-39.
The first specification commit/SHA pin remains pending under the explicit no-commit instruction. No release was made.

2026-09-10 USE-012 widened in both libraries: the transaction-boundary requirement anchors on `Repository.save`/`deleteById`
(.NET `SaveAsync`/`DeleteByIdAsync`) as well as on the domain-event publisher. Reason: WP-36 made events optional, so an
event-free saving use case had no rule demanding a unit of work although a repository may write one aggregate as several
statements. Same path analysis, same messages (`saves an aggregate` / `deletes an aggregate` / `publishes domain events`).
Fixtures: Java `transactions/savenoboundary`, `eventpolicy/free/BoundedSaveUseCase`; .NET `EventPolicy.Free.BoundedSaveUseCase`,
`Free.DeleteUseCase`. Both samples pass unchanged (all 21 saving use cases per sample already draw the boundary).

2026-09-10 the review branch is merged into `main` in both libraries and the release entries are written:
`dca-building-blocks` 0.2.0 + `dca-archunit` 0.4.0, `DomainCentric.BuildingBlocks` 0.1.1 + `DomainCentric.ArchRules`
(+`.Xunit`) 0.4.0. Nothing is pushed, tagged or published; the markers must be released before the rules that depend on
their exact version. `dca-spring` and `dca-archunit-spring-modulith` stay at 0.2.0-SNAPSHOT and follow afterwards.

## Errors

New in this repository — no Groovy source. `rules/ErrorHandlingRules.java` (`DCA-ERR-001` … `DCA-ERR-006`,
`name()` = `"errors"`), pinned to the two new building blocks `DomainException` and `UseCaseException`.
The decision behind the set, the naming and the limits is `docs/adr/adr-002-exception-base-types-and-error-rules.md`.

- **ERR-002 covers both directions in one rule.** The work package described it as "domain exceptions reside
  in the domain layer"; the mirror case — a use-case failure declared in an adapter — would otherwise need a
  seventh id. Both checks run in one rule and collect their findings together.
- **ERR-004 reuses the configured annotation roles** (`injectable`, `persistenceEntity`, `transactional`,
  `webController`, `restController`, `eventListener`), type level only. No role classifies a transport-status
  annotation, so the doctrine's own counter-example stays uncaught until such a role exists in both libraries.
- **ERR-005 is name-based**: forbidden suffixes `Error`, `Fault`, `Failure`; forbidden words `Http`, `Status`,
  `Response`. Whether the remaining name is a term of the Ubiquitous Language is not decidable here.
- **ERR-006 is informational.** ArchUnit's import model contains no `throw` and no `catch`, so neither "an
  adapter catches a generic exception" nor "a business rule is raised as a state exception" is checkable. The
  diagnostic lists incoming adapters that drive an input port and depend on neither failure type; the
  semantic checks belong to the review perspectives.
- **ERR-006 counts a switch over a closed result (WP-171, 2026-11-07).** A use case may return its expected
  refusals as cases of a sealed result; the package that switches over the cases translates them. A closed
  result is a sealed type an input port's method returns or its `UseCase<…>` interface binds; a package that
  refers to one of its permitted subclasses (recursively) is not listed. ArchUnit's import model sees neither
  the `checkcast` nor the type-switch bootstrap arguments of a pattern `switch`, so `ClassFileReferences` reads
  the class file's constant pool beside it. One reference to one case counts; exhaustiveness is the compiler's.
  The fixture compiles for Java 17, so its pattern switch is compiled by the test on a Java 21+ runtime.
- **ERR-008 — closed results without a refusal case (WP-171, 2026-11-07), experimental, informational.** New
  rule, same id in `dca-dotnet` and `dca-rust`. Selects the closed results ERR-006 knows (a sealed type an input
  port's public method returns or its `UseCase<…>` interface binds), restricted to the application layer and with
  commands and queries excluded; lists each one none of whose permitted subclasses, recursively, is assignable
  to the new `refusal` role of `DcaMarkers` (default `application.Refusal`). The marker is what the transaction
  boundaries and the `@Transactional` net of `dca-spring` roll back on. First written as an enforced rule
  demanding a refusal case; turned into a diagnostic the same day (decision "A"): a closed result may hold only
  successes (`Found | NoResult`, `Sent | AlreadySent`), and whether a case refuses is not visible in the type.
- **Port failures (WP-171, decision 8, 2026-11-07).** `PortException` → `InputPortException` → `UseCaseException`,
  and `PortException` → `OutputPortException`, abstract, in the building blocks' application package. Three new
  `DcaMarkers` roles. ERR-002 places every `portException` subtype in the application layer; ERR-003 accepts
  `useCaseException` or `outputPortException`; ERR-004/005/007 and TAC-025 select through `portException`.
  ERR-006 also lists an incoming-adapter class that names one of the three abstract bases (constant pool, so a
  `catch (PortException e)` is seen) — the generic catch the coordinator asked for, folded into the existing
  diagnostic rather than a new id.
- **ERR-009 — a domain exception is constructed only in the domain layer (WP-186, 2026-11-07), experimental,
  enforced.** New rule, same id in `dca-dotnet` and `dca-rust`. Reads `getConstructorCallsFromSelf()` and
  `getConstructorReferencesFromSelf()` of every scanned class outside `inDomain()`; a call whose target owner is
  assignable to the `domainException` role fails, except a constructor of a subtype chaining to its parent
  (`super(...)`/`this(...)`) and origins in the role's own package. Exact for bytecode constructions; reflection and
  generic factories are not seen.
- **ERR-010 — a port call is never wrapped in a catch of every failure (WP-143, 2026-11-20), experimental,
  enforced.** New rule, same id in `dca-dotnet`. Reads `getTryCatchBlocks()` of every code unit of a class in the
  incoming adapters or the application layer: a block whose try part calls a method of an interface assignable to
  the `inputPort` or `outputPort` role fails when a catch clause names `Exception`, `RuntimeException`, or the
  `portException` / `inputPortException` role itself. `Throwable` is left out — javac's own try-with-resources
  clause catches it. The import model has no throw site, so a clause that rethrows the caught failure is reported
  too; .NET reads `rethrow` from the IL and passes it.
- **The base types are excluded from every selection** by their package (`dev.domaincentric.dca.buildingblocks`):
  they are library code, and ERR-002 would otherwise report them as residing outside the project's layers.

## Additions 2026-10-10 — three rules from the audit

New in this repository, no Groovy source; each was proposed by a `dca-audit` run on the Java sample
for a shape the suite passed.

- **`DCA-HEX-013`** (`HexagonalRules.outgoingAdaptersMustNotDependOnInputPorts`): the reverse of
  `DCA-HEX-011`. Selects every outgoing adapter package, checks no dependency on the input-port role.
- **`DCA-TAC-023`** (`TacticalPatternRules.aggregateRootsHaveNoPublicConstructors`): selects concrete,
  non-record aggregate roots. Records are out because a record's canonical constructor cannot be
  hidden; the Java fixtures `Order` and `Category` moved to private constructors with `create` /
  `reconstitute`.
- **`DCA-STR-013`** (`StrategicPatternRules.eventsContractInterfacesExtendIntegrationEvent`): top-level
  interfaces below `<module>.<events>`. `package-info` compiles to a synthetic interface and is
  excluded by name; the good fixture carries one so the exclusion stays tested.


## 2026-11-07 — DCA-TAC-025: a yes/no fact may be a boolean field (WP-186)

- The field loop skips a field whose raw type is `boolean` or `java.lang.Boolean`; the parameter loop is unchanged,
  so a boolean parameter is still reported as a flag argument. The predicate test and the field test share
  `isBoolean(JavaClass)`, both on the raw type, so `List<Boolean>` is still reported. Constructors were never
  selected, which keeps a restoring constructor passing; a static factory taking a boolean is a method and is
  reported, like one taking a `String`. Same change in `dca-dotnet` (fields, and a `bool` property without a public
  setter) and `dca-rust` (fields). A public non-final boolean field - in .NET a public non-readonly field or a
  public non-init setter, in Rust a `pub` struct field - is one anyone may set and is reported as a flag argument.

## 2026-11-07 — DCA-TAC-026: an owned aggregate is loaded through its owner (WP-121)

New rule, same id in `dca-dotnet` and `dca-rust`, experimental, enforced. New marker `ddd.tactical.Owned<OWNER extends
Id>` and `DcaMarkers` role `owned` (inserted after `aggregateRoot`; the compatibility constructors fill it with the
library's type). Selects concrete classes assignable to both `owned` and `aggregateRoot`; reads the owner id type
from the type argument bound on `Owned` (through interfaces and superclasses, a type variable of an intermediate
type substituted), the aggregate id from the repository's second type argument or else the aggregate's `id()`.
The aggregate's repository interfaces (bound by type argument, by name where raw) each need one method — inherited
ones included — with a parameter of the aggregate id type and one of the owner id type (raw types, any position,
any name) whose return involves the aggregate (`Optional<A>`, `A`, a container). A boolean `exists…` does not
count. Raw `Owned` is reported. Not seen: whether a use case calls the scoped lookup (rule B of WP-121, not built);
a generic intermediate port whose parameters are type variables.

## 2026-11-07 — DCA-HEX-020: a claims-only check is declared on the route (WP-121 decision 2)

New rule, same id in `dca-dotnet` and `dca-rust`, experimental, informational. New `FrameworkAnnotations` role
`authorizationAnnotation` (last component; the 0.11.0 shape stays as a compatibility constructor). Reads
`getMethodCallsFromSelf()` of every class in `inIncomingAdapter()` (skipping `$deserializeLambda$`) and lists a call
whose name matches `is(User)?InRole|has(Any)?(Role|Authority)`. A first cut also matched the plain accessors
(`roles`, `authorities`, `getRoles`, `getAuthorities`) and listed six methods of the Java sample that issue tokens
or build the principal from an identity's roles — no decision among them — so the accessors went. An annotation's
expression is a constant, never a call, so a declared gate is never listed. Empty role: the rule returns nothing.

## 2026-11-08 — DCA-TAC-025: the reconstituting factory may take a boolean (WP-194 item 5)

A static method declared by the type, returning that type (raw), whose name is in
`DcaLayout.reconstitutingFactories()` (`reconstitute`, `restore` by default, compared lower-cased) skips its
`boolean`/`Boolean` parameters; its other parameters are checked as before. Same change in `dca-dotnet` (static,
`ReturnType == runtime type`), `dca-rust` (an associated function without a receiver whose return mentions `Self` or
the type, config key `reconstituting-factories`) and `dca-python` (a `classmethod`/`staticmethod` annotated to return
the class or `Self`, `[tool.dca] reconstituting-factories`). Recognised by name, not by a marker: the building
blocks of all four languages carry no reconstitution marker, and a marker would only restate the name.

## 2026-11-08 — DCA-ADV-021: domain services are used by the application only (WP-189)

New rule, same id in `dca-dotnet`, `dca-rust` and `dca-python`, experimental, enforced. Iterates `arch.classes()`;
a class whose outermost enclosing class is in `inApplication()` or carries the `domainService` role is skipped.
Every `getAccessesFromSelf()` whose target owner carries the `domainService` role is reported with its ArchUnit
description, except a `JavaConstructorCall` or `JavaConstructorReference` from a class in `inInfrastructure()` -
the composition root may build the service for a use case. A type reference (parameter, field, return) is no
access. `DCA-ADV-019` and `DCA-HEX-012` stay; their remedies name `DCA-ADV-021`.

## 2026-11-09 — DCA-HEX-021, DCA-USE-021, DCA-USE-022, DCA-TAC-025 negation enums (WP-193)

Three new rules, same ids in `dca-dotnet` and `dca-python`, experimental, enforced.

`DCA-HEX-021` iterates `arch.classes()` in `inOutgoingAdapter()` (nested classes share the package) and their
`getMethodCallsFromSelf()` whose target owner carries the `aggregateRoot` role; no aggregate root under scan, no
check. The target is resolved with `resolveMember()`: static passes, a `void` return is a change, otherwise a
`JavaFieldAccess` of type `SET` in the resolved method whose owner the root is assignable to is a change. An
unresolvable target is judged by its raw return type alone. `$deserializeLambda$` is skipped as in `DCA-HEX-016`. A resolved method whose owner's package equals the package
of `markers().aggregateRoot()` - the vocabulary's base, `BaseAggregateRoot.clearDomainEvents()` by default - passes;
agreed with the .NET twin (`ClearDomainEvents`). Setters are not recognised by name: a `setX` returning `void` is a
change by its return type, a fluent one by the field it sets.

`DCA-USE-021` reuses the `useCases(arch, layout)` selection of `DCA-USE-019` and `TypeInspection.instanceFields`
(inherited fields included, static and synthetic fields left out) - `DCA-ADV-012` checks static fields too, this
one does not, as the shared text says "every instance field".

`DCA-USE-022` selects every class under scan assignable to the `useCase` role's type except the type itself and
reads type argument 1 through `TypeInspection.typeArgument` - moved there from `TacticalPatternRules`, where
`DCA-TAC-026` and its repository lookup use it unchanged. A resolved `JavaClass` among the eight boxes and `String`
is bare; a `JavaParameterizedType` (`List<String>`), a type variable and `Void` pass. A type is reported only when
no direct supertype assignable to the contract binds the bare output already, so a port and the use case
implementing it are one finding.

`DCA-TAC-025`: an enum with `getEnumConstants().size() == 2` whose names, lower-cased without underscores, form one
of the fixed pairs or `prefix + other` for `not`, `no`, `non`, `un` is reported with the type's other findings.

## 2026-11-09 — DCA-ONI-004, DCA-LAY-008 (WP-53)

Two new rules, same ids in `dca-dotnet`, experimental, enforced: the shared twins of `DCA-NET-001` (synchronous
domain) and `DCA-NET-006` (no persistence or transaction API in the application layer), which stay released in
`dca-dotnet` until the twins are released and then retire with these ids as replacement. Title, rationale,
`selects` and `checks` are the same text in both libraries.

Both are plain `noClasses().that(inDomain()/inApplication()).should().dependOnClassesThat(...)` rules, so every
dependency ArchUnit records counts - signature, field, annotation, method body. The predicates read the layout of
the architecture under test (`arch.layout()`), not the one the set was built with. `DCA-ONI-004` matches a target's
base component type by name, equal or nested (`Flow$Publisher`); `DCA-LAY-008` matches by name prefix.
`DCA-LAY-008` exempts a target equal to, or nested in, an annotation of the `transactional` role
(`frameworkAnnotations().transactional()`) - the declarative boundary `DCA-LAY-004` accepts in the application
layer; programmatic APIs under the prefixes stay reported (decision of 2026-11-09, "declarative allowed").
`java.util.concurrent.Future` and `CompletionStage` are in the default beside the two types WP-53 named: they are the
interfaces `CompletableFuture` implements, and a domain declaring one is asynchronous the same way. `javax.sql.` is
in the default beside `java.sql.`: `DataSource` lives there.

`DCA-LAY-006` was assigned during WP-18 and dropped before release, so the new layered rule is `DCA-LAY-008`; there
is no sequential-id assertion for the layered set. Negative fixtures are their own trees,
`fixtures/asynchrony/{good,bad}` and `fixtures/persistenceapi/{good,bad}`; the shared hexagonal bad fixture is not
extended, the two ids are excluded from its `badFixtureFails` with that reason.

## 2026-11-20 — DCA-TAC-027: the model receives a domain gateway only as a parameter

New rule, same id in `dca-dotnet`, experimental, enforced. New
`DcaMarkers` role `domainGateway` (inserted after `specification`; the former canonical constructor stays as a
compatibility constructor and fills it with the library's type). Selects non-interface classes, abstract ones
included, assignable to `aggregateRoot`, `entity`, `value`, `factory` or `specification` and not themselves to
`domainGateway`. Reports, by base component type and through `TypeInspection.involvedTypes`: a declared field
(`getFields()`, static included) involving a gateway; a declared method whose generic return type involves one; a
`getMethodCallsFromSelf()` call on a non-gateway owner whose raw return type is a gateway (the locator); a
`getFieldAccessesFromSelf()` read of another type's field whose raw type is a gateway; a
`getConstructorCallsFromSelf()` call on a gateway implementation. A parameter and the calls on it pass; a constructor
that stores the parameter is reported for the field. A nested or anonymous class is a class of its own. A model method takes the gateway in its signature, as both shops do with the password hasher. Fixtures: `tactical.gateways.bad` (a field, a `List` field, a static field read from a
registry's field, a registry call, a method returning a gateway that constructs an implementation) and
`tactical.gateways.good` (an aggregate and a value taking it as a parameter, a domain service, a use case).

## Baseline dial in .NET (WP-52, 2026-11-09)

The .NET library now has `dca.rules.freeze` for the same ids as this one. Nothing changed here in what freezes;
`DcaRule.freezable()` was added so that `rules.json` can carry the set without an architecture, and the refusal
sentence is pinned by a test because .NET copies it verbatim.

## 2026-12-04 — DCA-TAC-028…031: the domain model cut along aggregate boundaries (WP-248)

Four new rules, same ids in `dca-dotnet`, experimental, enforced. `ModelPackages` derives the cut from the layout:
the model package of a class is its domain-layer placement plus `modelSubpackage`; the sub-package directly below it
is an *aggregate package* when it holds a concrete class assignable to `aggregateRoot`, else a *concept module*.
TAC-028: no root directly in the model package, no two roots in one aggregate package. TAC-029: the owning root of an
entity is the root whose instance state holds it (`TypeInspection.involvedTypes`, transitively through held
entities); held by one aggregate package → sits there; by two or more → reported; by none → must sit in some aggregate
package. TAC-030: no `getDirectDependenciesFromSelf()` (base component type) from one aggregate package to another of
the same model package; the model package and concept modules are free. TAC-031: a class directly in the model package
depends on no class of a sub-package. A fifth candidate - "an aggregate package references another only through
its identity type" - was dropped: TAC-030 forbids every such use, and the decision puts an identity two aggregates
need into the model package, so it adds no violation TAC-030 does not report. Fixtures `tactical.modelcut.good|bad`;
the `features.compat` fixture's model moved into `model/order/` because its whole-catalog test runs experimental rules.

## 2026-12-04 — DCA-TAC-032…034: events, specifications and factories with their aggregate (WP-248)

Three experimental rules, same ids in `dca-dotnet`, `dca-rust`, `dca-python`. Selection: the role (specifications
also by suffix, as ADV-017) anywhere in a domain layer, so an event in a separate `domain/event` package is reported.
032 "raises" = a constructor call, or a call of a static method of the event returning it, from a class of an aggregate package of the same model package (the event's own
calls excluded); one raiser → sits there, several → reported, none → not checked. 033 "over" = aggregate roots in
declared-method parameter types and supertype type arguments; 034 "of" = roots in declared-method return types at
any generic depth; exactly one aggregate package → sits there, else not checked. TAC-028/030 rationale updated:
events now live in aggregate packages. No released rule pins events to an `event` package (ADV-002 requires the
domain layer only). Fixtures `tactical.modelplacement.good|bad`.

## 2026-12-04 — DCA-TAC-035: an aggregate root is taken or returned whole by its repository only (WP-247)

Experimental, same id in `dca-dotnet`, `dca-rust`, `dca-python`. Selection: every interface with the output-port role,
any kind. For each concrete aggregate root, the ports whose method parameter or return types name it (unwrapped from
generic arguments and arrays, inherited methods with the port's type arguments resolved — the traversal DCA-HEX-022
uses) are at most one and that one has the repository role. Ids, values and read models are other types and pass.
Fixtures `tactical.rootports.good|bad`.

## 2026-12-11 — DCA-HEX-023, DCA-ONI-005, DCA-ONI-006: a port carries the model, the domain reaches nothing outside (WP-259)

Three experimental rules, same ids in `dca-dotnet`, `dca-rust`, `dca-python`; all three are single ArchUnit rules and
freezable. HEX-023 selects every interface with the output-port role and reads, per method (inherited ones with the
port's type arguments resolved - the traversal of DCA-HEX-022, extended by the throws clause), the parameter, return
and declared-failure types at any generic depth; reported: `java.io.File`, `java.nio.file..`, `java.nio.channels..`,
types assignable to `InputStream|OutputStream|Reader|Writer|IOException|UncheckedIOException`, `java.net` socket
types. Methods of `java..` supertypes (`Closeable.close()`) are not read. ONI-005 selects `inDomain()` (the shared
kernel's domain included, as LAY-002) and forbids dependencies on `java.io.File*`, `RandomAccessFile`, `Console`,
`PrintStream`, I/O failures, `java.nio.file..`, `java.nio.channels..`, `java.net..`, `ProcessBuilder`, `Process`,
plus calls of `Runtime.exec`, `System.getenv|getProperty|currentTimeMillis|nanoTime` and a zero-argument `now()` of
`java.time..`. ONI-006 forbids calls of `String.lines()`, `BufferedReader.readLine()|lines()` (subtypes included) and
`Scanner.nextLine()`; Java cannot read `split`'s separator from the bytecode, so its reading is narrower than Rust's
and Python's. The shared `hexagonal.good` fixture reads the system clock in its aggregate, so ONI-005 is excluded from
its good-fixture run; the `features.compat` aggregate now takes a `Clock`, because that fixture's whole-catalog test
runs experimental rules. Fixtures `hexagonal.medium.good|bad`, `outside.good|bad`, `linesplit.good|bad`.
