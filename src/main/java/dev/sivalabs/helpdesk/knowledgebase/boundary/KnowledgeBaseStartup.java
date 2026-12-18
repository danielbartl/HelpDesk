package dev.sivalabs.helpdesk.knowledgebase.boundary;

import dev.sivalabs.helpdesk.knowledgebase.control.KnowledgeBase;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Loads the knowledge base once the application is ready. */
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
}
