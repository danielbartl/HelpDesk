package dev.sivalabs.helpdesk.knowledgebase.boundary;

import dev.sivalabs.helpdesk.knowledgebase.control.KnowledgeBase;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Loads the knowledge base once the application is ready, and tries again until that works. */
@Component
class KnowledgeBaseStartup {
    private final KnowledgeBase knowledgeBase;

    KnowledgeBaseStartup(KnowledgeBase knowledgeBase) {
        this.knowledgeBase = knowledgeBase;
    }

    @EventListener(ApplicationReadyEvent.class)
    void load() {
        knowledgeBase.loadOnStartup();
    }

    @Scheduled(
            initialDelayString = "${helpdesk.knowledge-base.retry-interval}",
            fixedDelayString = "${helpdesk.knowledge-base.retry-interval}")
    void retry() {
        knowledgeBase.loadIfMissing();
    }
}
