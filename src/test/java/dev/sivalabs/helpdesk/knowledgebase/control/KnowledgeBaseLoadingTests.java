package dev.sivalabs.helpdesk.knowledgebase.control;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import dev.sivalabs.helpdesk.knowledgebase.entity.KnowledgeSnippet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * What the application's start leaves in the knowledge base when it can't or shan't load the documents (R1.6, R1.7,
 * R2.4): one document with the sections Gym, Pets and Parking.
 */
@ExtendWith(OutputCaptureExtension.class)
class KnowledgeBaseLoadingTests {

    @TempDir
    Path documents;

    @BeforeEach
    void givenADocumentWithThreeSections() throws IOException {
        Files.writeString(documents.resolve("rules.md"), """
                # Rules
                ## Gym
                Wipe down the equipment.
                ## Pets
                Up to two pets.
                ## Parking
                One slot per flat.
                """);
    }

    @Test
    @DisplayName("R1.6 — logs that the embedding model can't be reached and lets the application run")
    void givenTheEmbeddingModelCannotBeReached_whenTheApplicationStarts_thenItRunsAndTheLogSaysSo(CapturedOutput log) {
        // given
        var knowledgeBase = knowledgeBase(new AnEmbeddingModel(0), true);

        // when / then
        assertThatCode(knowledgeBase::loadOnStartup).doesNotThrowAnyException();
        assertThat(log).contains("Could not load the knowledge base");
        assertThat(knowledgeBase.isReady()).isFalse();
    }

    @Test
    @DisplayName("R1.6 — searches the sections loaded until the embedding model failed")
    void givenTheEmbeddingModelFailsAtTheThirdSection_whenTheApplicationStarts_thenTheFirstTwoAreFound() {
        // given
        var model = new AnEmbeddingModel(2);
        var knowledgeBase = knowledgeBase(model, true);

        // when
        knowledgeBase.loadOnStartup();

        // then
        model.recovers();
        assertThat(knowledgeBase.search("Anything", 3))
                .extracting(KnowledgeSnippet::section)
                .containsExactlyInAnyOrder("Gym", "Pets");
        assertThat(knowledgeBase.isReady()).isFalse();
    }

    @Test
    @DisplayName("R1.6 — has each section once when loading works at a later try")
    void givenLoadingFailedAtTheThirdSection_whenTryingAgainOnceTheModelIsBack_thenEverySectionIsFoundOnce() {
        // given
        var model = new AnEmbeddingModel(2);
        var knowledgeBase = knowledgeBase(model, true);
        knowledgeBase.loadOnStartup();
        model.recovers();

        // when
        knowledgeBase.loadIfMissing();

        // then
        assertThat(knowledgeBase.isReady()).isTrue();
        assertThat(knowledgeBase.search("Anything", 10))
                .extracting(KnowledgeSnippet::section)
                .containsExactlyInAnyOrder("Gym", "Pets", "Parking");
    }

    @Test
    @DisplayName("R1.6 — does not load again once the documents are loaded")
    void givenTheDocumentsAreLoaded_whenTheNextTryIsDue_thenTheEmbeddingModelIsNotAskedAgain() {
        // given
        var model = new AnEmbeddingModel(3);
        var knowledgeBase = knowledgeBase(model, true);
        knowledgeBase.loadOnStartup();

        // when
        knowledgeBase.loadIfMissing();

        // then
        assertThat(model.sectionsLeft).isZero();
    }

    @Test
    @DisplayName("R1.7 — loads nothing when loading at the start is switched off")
    void givenLoadingAtTheStartIsOff_whenTheApplicationStarts_thenNothingIsLoaded() {
        // given
        var knowledgeBase = knowledgeBase(new AnEmbeddingModel(3), false);

        // when
        knowledgeBase.loadOnStartup();
        knowledgeBase.loadIfMissing();

        // then
        assertThat(knowledgeBase.isReady()).isFalse();
        assertThat(knowledgeBase.search("Anything", 3)).isEmpty();
    }

    @Test
    @DisplayName("R2.4 — returns nothing while nothing is loaded")
    void givenNothingIsLoaded_whenAskingAQuestion_thenNothingIsFound() {
        // given
        var knowledgeBase = knowledgeBase(new AnEmbeddingModel(3), true);

        // when
        var sections = knowledgeBase.search("How many pets can I keep?", 3);

        // then
        assertThat(sections).isEmpty();
    }

    KnowledgeBase knowledgeBase(EmbeddingModel model, boolean loadOnStartup) {
        return new KnowledgeBase(
                SimpleVectorStore.builder(model).build(),
                new PathMatchingResourcePatternResolver(),
                new KnowledgeBaseProperties(documents.toUri() + "*.md", loadOnStartup));
    }

    /** Takes so many sections, then can't be reached until it recovers. Every text means the same to it. */
    static final class AnEmbeddingModel implements EmbeddingModel {
        private int sectionsLeft;

        AnEmbeddingModel(int sections) {
            sectionsLeft = sections;
        }

        void recovers() {
            sectionsLeft = Integer.MAX_VALUE;
        }

        @Override
        public float[] embed(Document document) {
            if (sectionsLeft-- <= 0) {
                throw new IllegalStateException("The embedding model cannot be reached");
            }
            return new float[] {1, 0};
        }

        @Override
        public float[] embed(String question) {
            return new float[] {1, 0};
        }

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            throw new UnsupportedOperationException("not needed here");
        }
    }
}
