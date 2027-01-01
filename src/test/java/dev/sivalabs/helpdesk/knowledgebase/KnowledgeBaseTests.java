package dev.sivalabs.helpdesk.knowledgebase;

import static org.assertj.core.api.Assertions.assertThat;

import dev.sivalabs.helpdesk.BaseIT;
import dev.sivalabs.helpdesk.knowledgebase.control.KnowledgeBase;
import dev.sivalabs.helpdesk.knowledgebase.entity.KnowledgeSnippet;
import java.util.Comparator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The knowledge base as the running application has it, loaded with the community's documents. How a document is split
 * and what happens when loading fails is tested in `control`, next to the code.
 */
class KnowledgeBaseTests extends BaseIT {

    @Autowired
    KnowledgeBase knowledgeBase;

    // R1: Load the documents

    @ParameterizedTest(name = "{0}")
    @CsvSource(
            delimiter = '|',
            value = {
                "amenities.md           | What are the swimming pool timings?",
                "community-rules.md     | How many pets can I keep in my flat?",
                "emergency-contacts.md  | Who do I call when I am stuck in the lift?",
                "maintenance-faq.md     | What do the ticket statuses mean?"
            })
    @DisplayName("R1.1 — has loaded every community document once the application runs")
    void givenTheApplicationHasStarted_whenAskingAboutADocumentsTopic_thenASectionOfThatDocumentIsFound(
            String document, String question) {
        // when
        var sections = knowledgeBase.search(question, 1);

        // then
        assertThat(sections).extracting(KnowledgeSnippet::source).containsExactly(document);
    }

    @Test
    @DisplayName("R1.8 — tells that the documents are loaded")
    void givenTheApplicationHasStarted_whenAskingWhetherTheDocumentsAreLoaded_thenTheyAre() {
        // when
        var ready = knowledgeBase.isReady();

        // then
        assertThat(ready).isTrue();
    }

    // R2: Find the sections for a question

    @Test
    @DisplayName("R2.1 — returns as many sections as asked for, the closest first")
    void givenTheCommunityDocuments_whenAskingForThreeSections_thenTheThreeClosestComeTheClosestFirst() {
        // when
        var sections = knowledgeBase.search("What are the swimming pool timings?", 3);

        // then
        assertThat(sections)
                .hasSize(3)
                .isSortedAccordingTo(
                        Comparator.comparing(KnowledgeSnippet::score).reversed());
        assertThat(sections.getFirst().section()).isEqualTo("Swimming pool");
    }

    @Test
    @DisplayName("R2.2 — returns a section with its file, title, heading, text and how close it is")
    void givenTheCommunityDocuments_whenAskingAboutPets_thenTheSectionSaysWhereItIsFromAndWhatItSays() {
        // when
        var sections = knowledgeBase.search("How many pets can I keep in my flat?", 1);

        // then
        assertThat(sections).singleElement().satisfies(pets -> {
            assertThat(pets.source()).isEqualTo("community-rules.md");
            assertThat(pets.documentTitle()).isEqualTo("Community Rules");
            assertThat(pets.section()).isEqualTo("Pets");
            assertThat(pets.text()).contains("up to two pets per flat");
            assertThat(pets.score()).isPositive();
        });
    }

    @Test
    @DisplayName("R2.3 — returns nothing for a blank question")
    void givenTheCommunityDocuments_whenAskingABlankQuestion_thenNothingIsFound() {
        // when
        var sections = knowledgeBase.search("  ", 3);

        // then
        assertThat(sections).isEmpty();
    }
}
