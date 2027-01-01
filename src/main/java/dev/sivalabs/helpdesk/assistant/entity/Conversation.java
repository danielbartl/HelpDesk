package dev.sivalabs.helpdesk.assistant.entity;

import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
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

    // The drafts whose ticket a request is creating right now; such a request doesn't survive either.
    private transient @Nullable HashSet<String> creating;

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

    /**
     * Claims a draft for the request that creates its ticket, until {@link #stopCreating}.
     *
     * @return false when its ticket exists already or another request is creating it
     */
    public synchronized boolean startCreating(String draftId) {
        if (creating == null) {
            creating = new HashSet<>();
        }
        return !createdTickets.containsKey(draftId) && creating.add(draftId);
    }

    /** Gives a claimed draft up: whether its ticket was created is settled. */
    public synchronized void stopCreating(String draftId) {
        if (creating != null) {
            creating.remove(draftId);
        }
    }

    /** Links a draft to the ticket created from it and says so. */
    public synchronized void created(TicketDraft draft, Long ticketId) {
        createdTickets.put(draft.id(), ticketId);
        add(ChatTurn.info("Ticket #" + ticketId + " \"" + draft.title()
                + "\" has been created. Open it from the draft above to follow its progress."));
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
