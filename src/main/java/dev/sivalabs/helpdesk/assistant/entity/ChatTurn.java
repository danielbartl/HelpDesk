package dev.sivalabs.helpdesk.assistant.entity;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * One message of a conversation with the assistant.
 *
 * @param id identifies the turn in its conversation, also after older turns were dropped
 * @param sources the knowledge base sections an answer drew on, as "Document - Section"; empty for the user's turns
 * @param error whether this is an apology because the assistant could not answer
 * @param drafts the tickets the assistant proposed in this turn, for the user to confirm
 */
public record ChatTurn(
        String id, Role role, String text, List<String> sources, boolean error, List<TicketDraft> drafts, Instant at)
        implements Serializable {

    public enum Role {
        USER,
        ASSISTANT
    }

    public ChatTurn {
        sources = List.copyOf(sources);
        drafts = List.copyOf(drafts);
    }

    public static ChatTurn user(String text) {
        return new ChatTurn(newId(), Role.USER, text, List.of(), false, List.of(), Instant.now());
    }

    public static ChatTurn answer(String text, List<String> sources, List<TicketDraft> drafts) {
        return new ChatTurn(newId(), Role.ASSISTANT, text, sources, false, drafts, Instant.now());
    }

    public static ChatTurn info(String text) {
        return new ChatTurn(newId(), Role.ASSISTANT, text, List.of(), false, List.of(), Instant.now());
    }

    public static ChatTurn failure(String text) {
        return new ChatTurn(newId(), Role.ASSISTANT, text, List.of(), true, List.of(), Instant.now());
    }

    public boolean isUser() {
        return role == Role.USER;
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }
}
