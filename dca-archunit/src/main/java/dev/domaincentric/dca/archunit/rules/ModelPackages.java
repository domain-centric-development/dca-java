package dev.domaincentric.dca.archunit.rules;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import dev.domaincentric.dca.archunit.DcaArchitecture;
import dev.domaincentric.dca.archunit.DcaLayout;
import dev.domaincentric.dca.archunit.DcaMarkers;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The cut of a domain-model package: the model package of a context ({@code <domain layer
 * package>.<model>}), the sub-package directly below it a type sits in, and which of those
 * sub-packages are aggregate packages - the ones that hold an aggregate root. A sub-package without
 * an aggregate root is a concept module.
 */
final class ModelPackages {

  private final DcaArchitecture arch;
  private final Set<String> aggregatePackages;

  ModelPackages(DcaArchitecture arch) {
    this.arch = arch;
    DcaMarkers markers = arch.layout().markers();
    this.aggregatePackages =
        arch.classes().stream()
            .filter(c -> isAggregateRoot(c, markers))
            .map(this::subPackage)
            .flatMap(Optional::stream)
            .collect(Collectors.toSet());
  }

  /** A concrete class assignable to the aggregate-root role. */
  static boolean isAggregateRoot(JavaClass type, DcaMarkers markers) {
    return markers.is("aggregateRoot").test(type)
        && !type.isInterface()
        && !type.getModifiers().contains(JavaModifier.ABSTRACT);
  }

  /** The model package of the class's context, when the class sits in the domain model. */
  Optional<String> modelPackage(JavaClass type) {
    if (!arch.inDomainModel().test(type)) {
      return Optional.empty();
    }
    return arch.placement(type)
        .filter(p -> p.layer() == DcaLayout.Layer.DOMAIN)
        .map(p -> p.layerPackage() + "." + arch.layout().modelSubpackage());
  }

  /**
   * The model package of the domain layer the class sits in, wherever in that layer it sits - for a
   * type the rules place by what it serves rather than by where it is.
   */
  Optional<String> modelPackageOfLayer(JavaClass type) {
    return arch.placement(type)
        .filter(p -> p.layer() == DcaLayout.Layer.DOMAIN)
        .map(p -> p.layerPackage() + "." + arch.layout().modelSubpackage());
  }

  /** Whether the class sits in the given package or below it. */
  static boolean sitsIn(JavaClass type, String pkg) {
    return type.getPackageName().equals(pkg) || type.getPackageName().startsWith(pkg + ".");
  }

  /** Whether the class sits directly in its model package. */
  boolean inModelPackageItself(JavaClass type) {
    return modelPackage(type).map(m -> m.equals(type.getPackageName())).orElse(false);
  }

  /** The sub-package directly below the model package the class sits in, at any depth below. */
  Optional<String> subPackage(JavaClass type) {
    return modelPackage(type)
        .filter(m -> type.getPackageName().startsWith(m + "."))
        .map(
            m -> {
              String rest = type.getPackageName().substring(m.length() + 1);
              int dot = rest.indexOf('.');
              return m + "." + (dot < 0 ? rest : rest.substring(0, dot));
            });
  }

  /** The aggregate package the class sits in, if its sub-package holds an aggregate root. */
  Optional<String> aggregatePackage(JavaClass type) {
    return subPackage(type).filter(aggregatePackages::contains);
  }
}
