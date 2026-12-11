package dev.domaincentric.dca.archunit.rules;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import dev.domaincentric.dca.archunit.DcaLayout;
import dev.domaincentric.dca.archunit.DcaMarkers;
import dev.domaincentric.dca.archunit.DcaRule;
import dev.domaincentric.dca.archunit.DcaRuleSet;
import java.util.List;

/**
 * Onion Architecture rules: the domain is the innermost layer — it depends on nothing but itself,
 * the building-blocks markers and a short allow-list of third-party packages.
 */
public final class OnionRules implements DcaRuleSet {

  private final DcaLayout layout;
  private final List<DcaRule> rules;

  public OnionRules(DcaLayout layout) {
    this.layout = layout;
    this.rules =
        List.of(
            domainMustNotAccessApplication(),
            domainMustBeFrameworkIndependent(),
            domainModelsMustNotHaveFrameworkAnnotations(),
            domainLayerMustStaySynchronous(),
            domainReachesNothingOutsideTheProcess(),
            domainSplitsNoTextIntoLines());
  }

  @Override
  public String name() {
    return "onion";
  }

  @Override
  public List<DcaRule> rules() {
    return rules;
  }

  public DcaRule domainMustNotAccessApplication() {
    return DcaRule.of(
            "DCA-ONI-001",
            "Domain must not access Application Services (Onion Architecture - Domain is innermost"
                + " layer)",
            "Domain is the innermost layer in onion architecture and should not depend on application"
                + " services",
            arch ->
                noClasses()
                    .that(arch.inDomain())
                    .should()
                    .dependOnClassesThat(arch.inApplication())
                    .allowEmptyShould(true))
        .selecting("Classes in <module>.domain.. of every module root.")
        .checking(
            "No dependency on a class in an application package of any module root"
                + " (<module>.application..), the module's own included. Dependencies on adapters"
                + " or infrastructure are covered by other rules, not this one.");
  }

  public DcaRule domainMustBeFrameworkIndependent() {
    return DcaRule.of(
            "DCA-ONI-002",
            "The Domain Model should be framework independent and should not use 3rd party libraries"
                + " when possible",
            "Domain should be framework-independent (Dependency Inversion Principle)",
            arch -> {
              // The domain packages of every module root - the shared kernel among them when it
              // owns a domain package - plus the packages the marker vocabulary declares the
              // domain-facing roles in: the tactical markers and the outgoing ports. Derived from
              // the roles rather than hard-wired, so a project that points the roles at its own
              // markers is not reported as depending on a foreign library inside its own domain.
              // Strategic annotations, the application-layer roles and input ports are
              // deliberately not on the list.
              DescribedPredicate<JavaClass> domain =
                  arch.inDomain()
                      .or(
                          JavaClass.Predicates.resideInAnyPackage(
                              layout
                                  .markers()
                                  .declaringPackagePatternsOf(DcaMarkers.DOMAIN_FACING_ROLES)
                                  .toArray(String[]::new)));
              DescribedPredicate<JavaClass> allowed =
                  domain.or(
                      JavaClass.Predicates.resideInAnyPackage(
                          layout.thirdPartyPackagesAllowedInDomain().toArray(String[]::new)));
              return classes()
                  .that(domain)
                  .should()
                  .onlyDependOnClassesThat(allowed)
                  .allowEmptyShould(true);
            })
        .selecting(
            "Classes in <module>.domain.. of every module root, plus the classes of the packages"
                + " the configured marker vocabulary declares its domain-facing roles in — the"
                + " tactical roles and the outgoing ports — when they are on the classpath under"
                + " scan. With the default vocabulary those are the building-blocks packages"
                + " ddd.tactical.. and hexagonal.port.out..; with a project's own markers they are"
                + " the packages those markers live in.")
        .checking(
            "Every dependency targets a class in one of those same packages or in an allowed"
                + " third-party package: by default java.., lombok.., org.apache.commons.lang3..,"
                + " org.apache.commons.collections4.. and org.jspecify.annotations... A logging"
                + " facade is deliberately not among them - which logging, validation or utility"
                + " library a domain model may see is a project decision, made with"
                + " withThirdPartyPackagesAllowedInDomain(...). The vocabulary's own packages are on the list"
                + " because they are derived from the roles, so pointing a role at another"
                + " library's type does not make that library a reported dependency. The"
                + " application-layer roles and the incoming ports are not on the list, nor are"
                + " the strategic annotations, nor the shared kernel unless it is a module root"
                + " with a domain layer of its own. A dependency on any other package is"
                + " reported.");
  }

  public DcaRule domainModelsMustNotHaveFrameworkAnnotations() {
    return DcaRule.check(
            "DCA-ONI-003",
            "Domain models must not carry prohibited framework metadata",
            "Domain objects carry no metadata for container management, persistence or transaction coordination",
            arch -> DomainMetadata.check(arch, "DCA-ONI-003"))
        .selecting(
            "Non-interface domain models in domain packages. Metadata ownership is exclusive: events, services, factories, specifications, then domain.model types.")
        .checking(
            "Direct or meta-annotations: types prohibit injectable, persistenceEntity and transactional roles; fields prohibit injectionSite and persistenceMapping; methods prohibit transactional and eventListener, plus injectionSite except on events; constructors prohibit injectionSite. Unclassified annotations are allowed by this check. Empty configured roles select no metadata; wiring is not established.");
  }

  /**
   * DCA-ONI-004 (experimental). The domain layer names none of the configured asynchronous types
   * ({@link DcaLayout#withAsynchronousTypes(String...)}).
   */
  public DcaRule domainLayerMustStaySynchronous() {
    return DcaRule.of(
            "DCA-ONI-004",
            "Domain layer must stay synchronous",
            "Asynchrony is an I/O concern of ports and adapters; a synchronous domain model stays"
                + " testable, deterministic and free of sync-over-async hazards",
            arch -> {
              List<String> asynchronous = arch.layout().asynchronousTypes();
              DescribedPredicate<JavaClass> asynchronousType =
                  DescribedPredicate.describe(
                      "a configured asynchronous type",
                      c -> isOrIsNestedIn(c.getBaseComponentType().getName(), asynchronous));
              return noClasses()
                  .that(arch.inDomain())
                  .should()
                  .dependOnClassesThat(asynchronousType)
                  .allowEmptyShould(true);
            })
        .experimental()
        .selecting("Types the layout places in the domain layer of every module root.")
        .checking(
            "No dependency on one of the configured asynchronous types, on a type nested in one or"
                + " on a generic form of one - in a signature, a field, an annotation or a method"
                + " body. The default names the platform's standard asynchronous types; other"
                + " awaitables, asynchronous sequences and a library's own reactive types are not"
                + " checked unless the layout setting for asynchronous types names them. The"
                + " application and adapter layers are not selected. An empty list checks nothing;"
                + " an empty selection passes.");
  }

  /**
   * DCA-ONI-005 (experimental). The domain uses none of the platform's ways out of the process:
   * file system, paths, network, processes, environment, system clock.
   */
  public DcaRule domainReachesNothingOutsideTheProcess() {
    return DcaRule.of(
            "DCA-ONI-005",
            "The domain reaches nothing outside the process",
            "DCA-ONI-002 keeps frameworks out of the domain but lets the platform library in, and"
                + " the platform library is where files, paths, sockets, processes, the"
                + " environment and the system clock are. A domain that reads a file, asks the"
                + " environment or the clock depends on the machine it runs on: it is neither"
                + " deterministic nor testable without that machine. Time and the outside reach"
                + " the domain through a port or as a value",
            arch ->
                noClasses()
                    .that(arch.inDomain())
                    .should()
                    .dependOnClassesThat(OUTSIDE_TYPES)
                    .orShould()
                    .callMethodWhere(OUTSIDE_CALLS)
                    .allowEmptyShould(true))
        .experimental()
        .selecting(
            "Classes in <module>.domain.. of every module root, the shared kernel's domain"
                + " included.")
        .checking(
            "No dependency - in a signature, a field, an annotation or a method body - on a type"
                + " of the platform's file system, paths, network or processes: a java.io type"
                + " named File*, java.io.RandomAccessFile, java.io.Console and java.io.PrintStream"
                + " (so a write to the standard output is reported), a type assignable to"
                + " java.io.IOException or java.io.UncheckedIOException, any type in"
                + " java.nio.file.., java.nio.channels.. or java.net.. except java.net.URI,"
                + " java.lang.ProcessBuilder and java.lang.Process, nested types included. A URI is"
                + " a value; a URL is not, its equals resolves the host over the network. And no call of Runtime.exec, of"
                + " System.getenv, System.getProperty, System.currentTimeMillis or"
                + " System.nanoTime, nor of a zero-argument now() of a java.time type - now(Clock)"
                + " with a clock handed in passes. In-memory streams and readers over a string, a"
                + " date or an instant held as a value and java.io.Serializable pass. The"
                + " application and adapter layers are not selected. An empty selection passes.",
            "hand the domain the value it needs - the instant, the setting, the content - or let"
                + " it ask through an output port the adapter implements");
  }

  /**
   * DCA-ONI-006 (experimental, heuristic). The domain calls none of the platform's methods that
   * split text into lines: reading a document line by line is the format's grammar, the adapter's
   * work.
   */
  public DcaRule domainSplitsNoTextIntoLines() {
    return DcaRule.of(
            "DCA-ONI-006",
            "The domain does not split text into lines (heuristic)",
            "Splitting text into lines is reading a document - the grammar of a file format, the"
                + " work of the adapter that reads the medium and hands the domain its model. A"
                + " domain that splits lines holds the document's text instead of the model, and"
                + " every change of the format reaches it. A value object that parses its own"
                + " short notation splits nothing into lines and passes",
            arch ->
                noClasses()
                    .that(arch.inDomain())
                    .should()
                    .callMethodWhere(LINE_SPLITS)
                    .allowEmptyShould(true))
        .experimental()
        .selecting(
            "Classes in <module>.domain.. of every module root, the shared kernel's domain"
                + " included.")
        .checking(
            "A heuristic over the calls. No call of String.lines(), of readLine() or lines() on a java.io.BufferedReader or"
                + " a subtype of it, or of java.util.Scanner.nextLine(). String.split and"
                + " Pattern.split are not reported whatever they split on: the bytecode carries"
                + " the call but not the separator it is handed, so this reading is narrower than"
                + " one over the source - a split on a line break or a tab passes here and is for"
                + " the review. Reading a file line by line is also reported by DCA-ONI-005. The"
                + " application and adapter layers are not selected. An empty selection passes.",
            "let the adapter read the document and hand the domain the model it describes");
  }

  /** Types of the platform's file system, paths, network and processes. */
  private static final DescribedPredicate<JavaClass> OUTSIDE_TYPES =
      DescribedPredicate.describe(
          "a type of the file system, paths, network or processes", OnionRules::isOutsideType);

  private static boolean isOutsideType(JavaClass type) {
    JavaClass base = type.getBaseComponentType();
    String name = base.getName();
    String pkg = base.getPackageName();
    String topLevel = name.contains("$") ? name.substring(0, name.indexOf('$')) : name;
    if (pkg.equals("java.io")
        && (topLevel.startsWith("java.io.File")
            || List.of("java.io.RandomAccessFile", "java.io.Console", "java.io.PrintStream")
                .contains(topLevel))) {
      return true;
    }
    if (base.isAssignableTo("java.io.IOException")
        || base.isAssignableTo("java.io.UncheckedIOException")) {
      return true;
    }
    return inPackageOrBelow(pkg, "java.nio.file")
        || inPackageOrBelow(pkg, "java.nio.channels")
        || (inPackageOrBelow(pkg, "java.net") && !topLevel.equals("java.net.URI"))
        || topLevel.equals("java.lang.ProcessBuilder")
        || topLevel.equals("java.lang.Process");
  }

  private static final List<String> SYSTEM_READS =
      List.of("getenv", "getProperty", "currentTimeMillis", "nanoTime");

  /** Calls that start a process, read the environment or read the system clock. */
  private static final DescribedPredicate<JavaMethodCall> OUTSIDE_CALLS =
      DescribedPredicate.describe(
          "starts a process, reads the environment or reads the system clock",
          call -> {
            String owner = call.getTargetOwner().getName();
            String method = call.getTarget().getName();
            int arity = call.getTarget().getRawParameterTypes().size();
            return (owner.equals("java.lang.Runtime") && method.equals("exec"))
                || (owner.equals("java.lang.System") && SYSTEM_READS.contains(method))
                || (inPackageOrBelow(call.getTargetOwner().getPackageName(), "java.time")
                    && method.equals("now")
                    && arity == 0);
          });

  /** Calls that split text into lines. */
  private static final DescribedPredicate<JavaMethodCall> LINE_SPLITS =
      DescribedPredicate.describe(
          "splits text into lines",
          call -> {
            JavaClass owner = call.getTargetOwner();
            String method = call.getTarget().getName();
            if (!call.getTarget().getRawParameterTypes().isEmpty()) {
              return false;
            }
            return (owner.getName().equals("java.lang.String") && method.equals("lines"))
                || (owner.isAssignableTo("java.io.BufferedReader")
                    && (method.equals("readLine") || method.equals("lines")))
                || (owner.getName().equals("java.util.Scanner") && method.equals("nextLine"));
          });

  private static boolean inPackageOrBelow(String pkg, String root) {
    return pkg.equals(root) || pkg.startsWith(root + ".");
  }

  /** The type itself, a generic form of it or a type nested in it. */
  private static boolean isOrIsNestedIn(String name, List<String> types) {
    for (String type : types) {
      if (name.equals(type) || name.startsWith(type + "$")) {
        return true;
      }
    }
    return false;
  }
}
