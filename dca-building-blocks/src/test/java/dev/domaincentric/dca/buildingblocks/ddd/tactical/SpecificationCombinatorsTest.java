package dev.domaincentric.dca.buildingblocks.ddd.tactical;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The combinators: evaluated in memory, and walked by an adapter into a query. */
class SpecificationCombinatorsTest {

  record Book(String genre, int pages) {}

  /** Leaf: a domain type whose state is a value. */
  record InGenre(String genre) implements Specification<Book> {
    @Override
    public boolean isSatisfiedBy(Book book) {
      return book.genre().equals(genre);
    }
  }

  record LongerThan(int pages) implements Specification<Book> {
    @Override
    public boolean isSatisfiedBy(Book book) {
      return book.pages() > pages;
    }
  }

  record Unmapped() implements Specification<Book> {
    @Override
    public boolean isSatisfiedBy(Book book) {
      return true;
    }
  }

  /** What an outgoing adapter does: composites generically, each leaf by its own mapping. */
  static String toWhere(Specification<Book> spec) {
    if (spec instanceof AndSpecification<Book> s) {
      return "(" + toWhere(s.left()) + " AND " + toWhere(s.right()) + ")";
    }
    if (spec instanceof OrSpecification<Book> s) {
      return "(" + toWhere(s.left()) + " OR " + toWhere(s.right()) + ")";
    }
    if (spec instanceof NotSpecification<Book> s) {
      return "NOT " + toWhere(s.negated());
    }
    if (spec instanceof AllOfSpecification<Book> s) {
      return s.operands().isEmpty()
          ? "TRUE"
          : s.operands().stream()
              .map(SpecificationCombinatorsTest::toWhere)
              .collect(Collectors.joining(" AND ", "(", ")"));
    }
    if (spec instanceof AnyOfSpecification<Book> s) {
      return s.operands().isEmpty()
          ? "FALSE"
          : s.operands().stream()
              .map(SpecificationCombinatorsTest::toWhere)
              .collect(Collectors.joining(" OR ", "(", ")"));
    }
    if (spec instanceof InGenre s) {
      return "genre = '" + s.genre() + "'";
    }
    if (spec instanceof LongerThan s) {
      return "pages > " + s.pages();
    }
    throw new IllegalArgumentException("no query for " + spec.getClass().getSimpleName());
  }

  private final Book shortNovel = new Book("novel", 120);
  private final Book longNovel = new Book("novel", 800);
  private final Book longEssay = new Book("essay", 500);

  @Test
  void andOrNotEvaluateInMemory() {
    Specification<Book> novel = new InGenre("novel");
    Specification<Book> isLong = new LongerThan(300);
    assertTrue(novel.and(isLong).isSatisfiedBy(longNovel));
    assertFalse(novel.and(isLong).isSatisfiedBy(shortNovel));
    assertTrue(novel.or(isLong).isSatisfiedBy(longEssay));
    assertTrue(isLong.not().isSatisfiedBy(shortNovel));
  }

  @Test
  void allOfAndAnyOfEvaluateInMemory() {
    Specification<Book> all =
        Specification.allOf(List.of(new InGenre("novel"), new LongerThan(300)));
    Specification<Book> any =
        Specification.anyOf(List.of(new InGenre("essay"), new LongerThan(700)));
    assertTrue(all.isSatisfiedBy(longNovel));
    assertFalse(all.isSatisfiedBy(longEssay));
    assertTrue(any.isSatisfiedBy(longNovel));
    assertFalse(any.isSatisfiedBy(shortNovel));
    assertTrue(Specification.<Book>allOf(List.of()).isSatisfiedBy(shortNovel));
    assertFalse(Specification.<Book>anyOf(List.of()).isSatisfiedBy(shortNovel));
  }

  @Test
  void anAdapterWalksTheTreeIntoAQuery() {
    Specification<Book> spec =
        new InGenre("novel")
            .and(new LongerThan(300).not())
            .or(Specification.anyOf(List.of(new InGenre("essay"), new InGenre("poem"))));
    assertEquals(
        "((genre = 'novel' AND NOT pages > 300) OR (genre = 'essay' OR genre = 'poem'))",
        toWhere(spec));
    assertTrue(spec instanceof CompositeSpecification<Book>);
  }

  @Test
  void anAdapterRefusesALeafItCannotTranslate() {
    assertThrows(
        IllegalArgumentException.class, () -> toWhere(new InGenre("novel").and(new Unmapped())));
  }

  @Test
  void combinatorsAreValues() {
    assertEquals(
        new AndSpecification<>(new InGenre("novel"), new LongerThan(3)),
        new InGenre("novel").and(new LongerThan(3)));
    assertThrows(NullPointerException.class, () -> new InGenre("novel").and(null));
  }
}
