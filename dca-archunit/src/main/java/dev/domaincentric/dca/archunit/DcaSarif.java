package dev.domaincentric.dca.archunit;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import dev.domaincentric.dca.archunit.catalog.RuleCatalog;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Writes one run of the rule suite as a SARIF 2.1.0 file: every rule of the catalog with its state
 * in this run, and one result per violation with the source file relative to the project root and
 * the line where the violation names one.
 *
 * <p>Configured through {@code dca-archunit.properties}: {@code dca.sarif.enabled} ({@code false}
 * writes nothing), {@code dca.sarif.path} (default {@code build/dca/rules.sarif}, {@code
 * target/dca/rules.sarif} in a Maven module), {@code dca.sarif.root} (default: the nearest
 * directory at or above the working directory that holds {@code .git}). The environment variables
 * {@code DCA_SARIF} (a path, or {@code off}) and {@code DCA_SARIF_ROOT} take precedence.
 */
public final class DcaSarif {

  /** The default target of a Gradle build, relative to the working directory. */
  public static final String GRADLE_PATH = "build/dca/rules.sarif";

  /** The default target of a Maven build, relative to the working directory. */
  public static final String MAVEN_PATH = "target/dca/rules.sarif";

  private static final String ROOT_ID = "PROJECTROOT";
  private static final Pattern BRACKETED = Pattern.compile("<([^<>]+)>");
  private static final Pattern DOTTED = Pattern.compile("\\b[a-z_][\\w]*(?:\\.[\\w$]+)+");
  private static final Pattern SOURCE_LINE =
      Pattern.compile("\\(([\\w$]+\\.(?:java|kt)):(\\d+)\\)");
  private static final Set<String> SKIPPED_DIRECTORIES =
      Set.of(".git", ".gradle", "build", "target", "node_modules", "out", "bin", "obj", ".idea");

  private DcaSarif() {}

  /**
   * Where a run is written, and against which root its paths are relative.
   *
   * @param enabled whether the run is written at all
   * @param target the file to write
   * @param root the project root the artifact paths are relative to
   */
  public record Settings(boolean enabled, Path target, Path root) {

    /** The settings from the properties, the environment and the run's start directory. */
    public static Settings resolve(Properties properties, Map<String, String> env, Path start) {
      Path base = start.toAbsolutePath().normalize();
      String fromEnv = env.get("DCA_SARIF");
      boolean enabled =
          fromEnv != null
              ? !"off".equalsIgnoreCase(fromEnv.trim())
              : !"false".equalsIgnoreCase(properties.getProperty("dca.sarif.enabled", "").trim());
      String path =
          fromEnv != null && !"off".equalsIgnoreCase(fromEnv.trim())
              ? fromEnv.trim()
              : properties.getProperty("dca.sarif.path", "").trim();
      if (path.isEmpty()) {
        boolean maven =
            Files.exists(base.resolve("pom.xml"))
                && !Files.exists(base.resolve("build.gradle"))
                && !Files.exists(base.resolve("build.gradle.kts"));
        path = maven ? MAVEN_PATH : GRADLE_PATH;
      }
      String rootSetting =
          Optional.ofNullable(env.get("DCA_SARIF_ROOT"))
              .orElse(properties.getProperty("dca.sarif.root", ""))
              .trim();
      Path root = rootSetting.isEmpty() ? gitRoot(base) : base.resolve(rootSetting).normalize();
      return new Settings(enabled, base.resolve(path).normalize(), root);
    }

    private static Path gitRoot(Path start) {
      for (Path dir = start; dir != null; dir = dir.getParent()) {
        if (Files.exists(dir.resolve(".git"))) {
          return dir;
        }
      }
      return start;
    }
  }

  /** Writes the run to the target of the settings, unless they switch writing off. */
  public static void write(
      Settings settings,
      DcaArchitecture architecture,
      DcaRuleSelection selection,
      Map<String, DcaRuleOutcome> outcomes) {
    if (!settings.enabled()) {
      return;
    }
    String document = render(architecture, selection, outcomes, settings.root());
    try {
      Path parent = settings.target().getParent();
      if (parent != null) {
        Files.createDirectories(parent);
      }
      Files.writeString(settings.target(), document, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot write " + settings.target(), e);
    }
  }

  /**
   * The run as a SARIF document: every rule of the catalog in catalog order, its state under the
   * selection, and a result for every violation in the outcomes.
   */
  public static String render(
      DcaArchitecture architecture,
      DcaRuleSelection selection,
      Map<String, DcaRuleOutcome> outcomes,
      Path root) {
    Path projectRoot = root.toAbsolutePath().normalize();
    SourceIndex sources = new SourceIndex(projectRoot, architecture.classes());
    StringBuilder rules = new StringBuilder();
    StringBuilder overrides = new StringBuilder();
    StringBuilder results = new StringBuilder();
    int index = 0;
    for (DcaRuleSet set : DcaRules.ruleSets(architecture.layout())) {
      for (DcaRule rule : set.rules()) {
        Descriptor descriptor = Descriptor.of(set.name(), rule, selection);
        append(rules, descriptor.json(rule));
        if (descriptor.overridden()) {
          append(
              overrides,
              "{\"descriptor\": {\"id\": "
                  + quote(rule.id())
                  + ", \"index\": "
                  + index
                  + "}, \"configuration\": {\"enabled\": "
                  + descriptor.enabled()
                  + ", \"level\": "
                  + quote(descriptor.level())
                  + "}}");
        }
        DcaRuleOutcome outcome = outcomes.get(rule.id());
        String level = outcome == null ? null : levelOf(rule, outcome);
        if (level != null) {
          for (String violation : outcome.violations()) {
            append(results, result(rule.id(), index, level, violation, sources, projectRoot));
          }
        }
        index++;
      }
    }
    return "{\n"
        + "\"$schema\": \"https://json.schemastore.org/sarif-2.1.0.json\",\n"
        + "\"version\": \"2.1.0\",\n"
        + "\"runs\": [{\n"
        + "\"tool\": {\"driver\": {\"name\": \"dca-archunit\", \"version\": "
        + quote(RuleCatalog.version())
        + ", \"rules\": [\n"
        + rules
        + "\n]}},\n"
        + "\"originalUriBaseIds\": {\""
        + ROOT_ID
        + "\": {\"uri\": "
        + quote(rootUri(projectRoot))
        + "}},\n"
        + "\"invocations\": [{\"executionSuccessful\": true, \"ruleConfigurationOverrides\": [\n"
        + overrides
        + "\n]}],\n"
        + "\"results\": [\n"
        + results
        + "\n]\n"
        + "}]\n"
        + "}\n";
  }

  /** The level of the violations of an outcome, or {@code null} when it carries none. */
  private static String levelOf(DcaRule rule, DcaRuleOutcome outcome) {
    return switch (outcome.status()) {
      case FAILED -> "error";
      case WARNED -> "warning";
      case PASSED -> rule.kind() == DcaRule.Kind.INFORMATIONAL ? "note" : null;
      case SKIPPED -> null;
    };
  }

  private static String result(
      String ruleId,
      int index,
      String level,
      String violation,
      SourceIndex sources,
      Path projectRoot) {
    String text = violation.strip();
    String prefix = "[" + ruleId + "] ";
    if (text.startsWith(prefix)) {
      text = text.substring(prefix.length()).strip();
    }
    StringBuilder json =
        new StringBuilder("{\"ruleId\": ")
            .append(quote(ruleId))
            .append(", \"ruleIndex\": ")
            .append(index)
            .append(", \"level\": ")
            .append(quote(level))
            .append(", \"message\": {\"text\": ")
            .append(quote(text))
            .append('}');
    sources
        .locate(text)
        .ifPresent(
            location -> {
              json.append(
                      ", \"locations\": [{\"physicalLocation\": {\"artifactLocation\": {\"uri\": ")
                  .append(quote(uriOf(projectRoot.relativize(location.file()))))
                  .append(", \"uriBaseId\": \"")
                  .append(ROOT_ID)
                  .append("\"}");
              if (location.line() > 0) {
                json.append(", \"region\": {\"startLine\": ").append(location.line()).append('}');
              }
              json.append("}}]");
            });
    return json.append('}').toString();
  }

  /** A rule's descriptor and its state in this run. */
  private record Descriptor(
      String set,
      String state,
      boolean defaultEnabled,
      String defaultLevel,
      boolean enabled,
      String level,
      Optional<String> reason) {

    static Descriptor of(String set, DcaRule rule, DcaRuleSelection selection) {
      boolean experimental = rule.maturity() == DcaRule.Maturity.EXPERIMENTAL;
      boolean informational = rule.kind() == DcaRule.Kind.INFORMATIONAL;
      DcaSeverity severity = selection.severityOf(rule.id());
      String state;
      if (!selection.includes(set, rule.id()) || severity == DcaSeverity.OFF) {
        state = "disabled";
      } else if (experimental && !selection.includesExperimental()) {
        state = "experimental-off";
      } else {
        state = "enabled";
      }
      String defaultLevel = informational ? "note" : "error";
      String level =
          informational ? "note" : severity == DcaSeverity.WARN ? "warning" : defaultLevel;
      boolean lowered = "disabled".equals(state) || severity == DcaSeverity.WARN;
      return new Descriptor(
          set,
          state,
          !experimental,
          defaultLevel,
          "enabled".equals(state),
          level,
          lowered ? selection.reasonFor(rule.id()) : Optional.empty());
    }

    boolean overridden() {
      return enabled != defaultEnabled || !level.equals(defaultLevel);
    }

    String json(DcaRule rule) {
      return "{\"id\": "
          + quote(rule.id())
          + ", \"shortDescription\": {\"text\": "
          + quote(rule.title())
          + "}, \"fullDescription\": {\"text\": "
          + quote(rule.rationale())
          + "}, \"defaultConfiguration\": {\"enabled\": "
          + defaultEnabled
          + ", \"level\": "
          + quote(defaultLevel)
          + "}, \"properties\": {\"set\": "
          + quote(set)
          + ", \"maturity\": "
          + quote(rule.maturity() == DcaRule.Maturity.EXPERIMENTAL ? "experimental" : "released")
          + ", \"status\": "
          + quote(rule.kind() == DcaRule.Kind.INFORMATIONAL ? "informational" : "enforced")
          + ", \"state\": "
          + quote(state)
          + reason.map(text -> ", \"reason\": " + quote(text)).orElse("")
          + "}}";
    }
  }

  /** A violation's place: the source file and its line, {@code 0} when the line is unknown. */
  record Location(Path file, int line) {}

  /**
   * Finds the source file of a class a violation names: the class from the import, its source file
   * attribute and package, and the file of that name under the project root.
   */
  static final class SourceIndex {
    private final Path root;
    private final JavaClasses classes;
    private List<Path> files;

    SourceIndex(Path root, JavaClasses classes) {
      this.root = root;
      this.classes = classes;
    }

    Optional<Location> locate(String violation) {
      Optional<JavaClass> type = namedClass(violation);
      if (type.isEmpty()) {
        return Optional.empty();
      }
      Optional<String> fileName = type.get().getSource().flatMap(source -> source.getFileName());
      if (fileName.isEmpty()) {
        return Optional.empty();
      }
      String packagePath = type.get().getPackageName().replace('.', '/');
      String suffix = (packagePath.isEmpty() ? "" : packagePath + "/") + fileName.get();
      Optional<Path> file = find(suffix);
      if (file.isEmpty()) {
        return Optional.empty();
      }
      int line = 0;
      Matcher matcher = SOURCE_LINE.matcher(violation);
      while (matcher.find()) {
        if (matcher.group(1).equals(fileName.get())) {
          line = Integer.parseInt(matcher.group(2));
          break;
        }
      }
      return Optional.of(new Location(file.get(), line));
    }

    /** The first class of the import a violation names, in angle brackets or as a dotted name. */
    private Optional<JavaClass> namedClass(String violation) {
      List<String> candidates = new ArrayList<>();
      Matcher bracketed = BRACKETED.matcher(violation);
      while (bracketed.find()) {
        candidates.add(bracketed.group(1));
      }
      Matcher dotted = DOTTED.matcher(violation);
      while (dotted.find()) {
        candidates.add(dotted.group());
      }
      for (String candidate : candidates) {
        String name = candidate;
        int paren = name.indexOf('(');
        if (paren >= 0) {
          name = name.substring(0, paren);
        }
        while (!name.isEmpty()) {
          if (classes.contain(name)) {
            return Optional.of(classes.get(name));
          }
          int dot = Math.max(name.lastIndexOf('.'), name.lastIndexOf('$'));
          if (dot < 0) {
            break;
          }
          name = name.substring(0, dot);
        }
      }
      return Optional.empty();
    }

    /** The source file whose path ends in the package path and file name; main sources first. */
    private Optional<Path> find(String suffix) {
      String withSlash = "/" + suffix;
      Path best = null;
      for (Path file : files()) {
        String path = "/" + uriOf(root.relativize(file));
        if (path.endsWith(withSlash)) {
          if (path.contains("/src/main/")) {
            return Optional.of(file);
          }
          if (best == null) {
            best = file;
          }
        }
      }
      return Optional.ofNullable(best);
    }

    private List<Path> files() {
      if (files == null) {
        List<Path> found = new ArrayList<>();
        try {
          Files.walkFileTree(
              root,
              new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                  // A directory holding its own .git is another checkout (a worktree, a nested
                  // repository): its copies of the same classes are not this project's sources.
                  return !dir.equals(root)
                          && (SKIPPED_DIRECTORIES.contains(dir.getFileName().toString())
                              || Files.exists(dir.resolve(".git")))
                      ? FileVisitResult.SKIP_SUBTREE
                      : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                  String name = file.getFileName().toString();
                  if (name.endsWith(".java") || name.endsWith(".kt")) {
                    found.add(file);
                  }
                  return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                  return FileVisitResult.CONTINUE;
                }
              });
        } catch (IOException e) {
          throw new UncheckedIOException("Cannot read the sources under " + root, e);
        }
        files = found;
      }
      return files;
    }
  }

  private static String uriOf(Path relative) {
    List<String> parts = new ArrayList<>();
    relative.forEach(part -> parts.add(part.toString()));
    return String.join("/", parts);
  }

  private static String rootUri(Path root) {
    String uri = root.toUri().toString();
    return uri.endsWith("/") ? uri : uri + "/";
  }

  private static void append(StringBuilder list, String element) {
    if (!list.isEmpty()) {
      list.append(",\n");
    }
    list.append("  ").append(element);
  }

  static String quote(String text) {
    if (text == null) {
      return "null";
    }
    StringBuilder sb = new StringBuilder("\"");
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      switch (c) {
        case '"' -> sb.append("\\\"");
        case '\\' -> sb.append("\\\\");
        case '\n' -> sb.append("\\n");
        case '\r' -> sb.append("\\r");
        case '\t' -> sb.append("\\t");
        default -> {
          if (c < 0x20) {
            sb.append(String.format("\\u%04x", (int) c));
          } else {
            sb.append(c);
          }
        }
      }
    }
    return sb.append('"').toString();
  }
}
