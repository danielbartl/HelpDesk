package dev.sivalabs.helpdesk.knowledgebase.control;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

/** How a document is split into the sections that can be found (R1.2 to R1.5). */
class MarkdownSectionsTests {

    @Test
    @DisplayName("R1.2 — makes each ## heading a section, its text preceded by the document's title and the heading")
    void givenADocumentWithTwoHeadings_whenSplittingIt_thenEachIsASectionWithTheTitleAndItsHeading() {
        // given
        var rules = """
                # Community Rules

                ## Quiet hours
                From 10 PM to 7 AM.

                ## Pets
                Up to two pets.
                """;

        // when
        var sections = MarkdownSections.split("rules.md", rules);

        // then
        assertThat(sections)
                .extracting(Document::getText)
                .containsExactly(
                        "Community Rules - Quiet hours\n\nFrom 10 PM to 7 AM.",
                        "Community Rules - Pets\n\nUp to two pets.");
        assertThat(sections.getFirst().getMetadata())
                .containsEntry("source", "rules.md")
                .containsEntry("documentTitle", "Community Rules")
                .containsEntry("section", "Quiet hours");
    }

    @Test
    @DisplayName("R1.3 — leaves out the text before the first heading and a heading without text")
    void givenAnIntroductionAndAHeadingWithoutText_whenSplittingTheDocument_thenBothAreLeftOut() {
        // given
        var rules = """
                # Community Rules
                Intro that is not a section.

                ## Pets
                Up to two pets.

                ## Empty

                """;

        // when
        var sections = MarkdownSections.split("rules.md", rules);

        // then
        assertThat(sections).extracting(Document::getText).containsExactly("Community Rules - Pets\n\nUp to two pets.");
    }

    @Test
    @DisplayName("R1.4 — keeps a document without a ## heading whole, named after the document")
    void givenADocumentWithoutSections_whenSplittingIt_thenItIsOneSectionNamedAfterTheDocument() {
        // given
        var note = "# Note\nJust one paragraph.";

        // when
        var sections = MarkdownSections.split("note.md", note);

        // then
        assertThat(sections).singleElement().satisfies(section -> {
            assertThat(section.getText()).isEqualTo("# Note\nJust one paragraph.");
            assertThat(section.getMetadata()).containsEntry("section", "Note");
        });
    }

    @Test
    @DisplayName("R1.5 — uses the file name as the title of a document without one")
    void givenADocumentWithoutATitle_whenSplittingIt_thenItsSectionsNameTheFile() {
        // given
        var untitled = "## Pets\nUp to two pets.";

        // when
        var sections = MarkdownSections.split("rules.md", untitled);

        // then
        assertThat(sections).singleElement().satisfies(section -> {
            assertThat(section.getText()).isEqualTo("rules.md - Pets\n\nUp to two pets.");
            assertThat(section.getMetadata()).containsEntry("documentTitle", "rules.md");
        });
    }
}
