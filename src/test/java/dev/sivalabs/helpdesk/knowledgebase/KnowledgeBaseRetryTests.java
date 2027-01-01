package dev.sivalabs.helpdesk.knowledgebase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.sivalabs.helpdesk.knowledgebase.control.KnowledgeBase;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** A start of the knowledge base alone, with an embedding model that is not there yet. */
class KnowledgeBaseRetryTests {

    @Test
    @DisplayName("R1.6 — loads the documents by itself once the embedding model is back")
    void givenTheEmbeddingModelCannotBeReachedAtTheStart_whenItIsBack_thenTheDocumentsAreLoaded() {
        // given
        try (var application = new SpringApplicationBuilder(KnowledgeBaseAlone.class)
                .web(WebApplicationType.NONE)
                .run("--helpdesk.knowledge-base.retry-interval=50ms")) {
            var knowledgeBase = application.getBean(KnowledgeBase.class);
            assertThat(knowledgeBase.isReady()).isFalse();

            // when
            application.getBean(AnEmbeddingModel.class).reachable = true;

            // then
            await().atMost(Duration.ofSeconds(10)).until(knowledgeBase::isReady);
        }
    }

    @EnableScheduling
    @ComponentScan(basePackageClasses = KnowledgeBaseRetryTests.class)
    static class KnowledgeBaseAlone {

        @Bean
        AnEmbeddingModel embeddingModel() {
            return new AnEmbeddingModel();
        }
    }

    static class AnEmbeddingModel implements EmbeddingModel {
        volatile boolean reachable;

        @Override
        public float[] embed(Document document) {
            if (!reachable) {
                throw new IllegalStateException("The embedding model cannot be reached");
            }
            return new float[] {1, 0};
        }

        @Override
        public float[] embed(String text) {
            return new float[] {1, 0};
        }

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            throw new UnsupportedOperationException("not needed here");
        }
    }
}
