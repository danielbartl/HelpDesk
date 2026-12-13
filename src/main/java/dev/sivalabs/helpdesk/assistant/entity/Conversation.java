package dev.sivalabs.helpdesk.assistant.entity;

import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The signed-in user's conversation with the assistant, kept in their HTTP session: it ends when they sign out, and
 * only the most recent {@link #MAX_TURNS} turns are kept. Questions are answered in the background, so the
 * conversation may change between two requests.
 */
public final class Conversation implements Serializable {
    public static final int MAX_TURNS = 40;
    private static final String ATTRIBUTE = Conversation.class.getName();

    private final ArrayList<ChatTurn> turns = new ArrayList<>();
    private final HashMap<String, Long> createdTickets = new HashMap<>();

    // The background work answering these questions doesn't survive the session being stored, so they don't either.
    private transient @Nullable LinkedHashMap<String, PendingReply> pending;

    public static Conversation of(HttpSession session) {
        if (session.getAttribute(ATTRIBUTE) instanceof Conversation conversation) {
            return conversation;
        }
        var conversation = new Conversation();
        session.setAttribute(ATTRIBUTE, conversation);
        return conversation;
    }

    public static void clear(HttpSession session) {
        session.removeAttribute(ATTRIBUTE);
    }

    public synchronized List<ChatTurn> turns() {
        return List.copyOf(turns);
    }

    /** Whether a question is still waiting for its answer. */
    public synchronized boolean isAnswering() {
        return !pending().isEmpty();
    }

    /** Adds the user's question and keeps it pending until {@link #answer} adds its answer. */
    public synchronized PendingReply ask(String question) {
        var reply = new PendingReply(UUID.randomUUID().toString(), question, List.copyOf(turns));
        add(ChatTurn.user(question));
        pending().put(reply.id(), reply);
        return reply;
    }

    /** Adds the answer to a pending question, unless the question was answered already. */
    public synchronized void answer(PendingReply question, ChatTurn answer) {
        if (pending().remove(question.id()) != null) {
            add(answer);
        }
    }

    /** A draft proposed in this conversation, if it is still shown. */
    public synchronized Optional<TicketDraft> findDraft(String draftId) {
        return turns.stream()
                .flatMap(t -> t.drafts().stream())
                .filter(d -> d.id().equals(draftId))
                .findFirst();
    }

    /** The tickets created from drafts of this conversation: draft id to ticket id. */
    public synchronized Map<String, Long> createdTickets() {
        return Map.copyOf(createdTickets);
    }

    public synchronized void markCreated(String draftId, Long ticketId) {
        createdTickets.put(draftId, ticketId);
    }

    public synchronized void add(ChatTurn turn) {
        turns.add(turn);
        while (turns.size() > MAX_TURNS) {
            turns.removeFirst();
        }
    }

    private Map<String, PendingReply> pending() {
        if (pending == null) {
            pending = new LinkedHashMap<>();
        }
        return pending;
    }
}
