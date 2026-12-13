package dev.sivalabs.helpdesk.assistant.entity;

import java.io.Serializable;
import java.util.List;

/**
 * A question the user sent that the assistant has not answered yet.
 *
 * @param history the conversation before the question
 */
public record PendingReply(String id, String question, List<ChatTurn> history) implements Serializable {

    public PendingReply {
        history = List.copyOf(history);
    }
}
