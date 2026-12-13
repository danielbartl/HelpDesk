package dev.sivalabs.helpdesk.assistant.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.behaviors.MessageBehavior;
import dev.jbaby.shadwick.behaviors.MessageListBehavior;
import dev.jbaby.shadwick.components.SwBadge;
import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwDescriptionList;
import dev.jbaby.shadwick.components.SwEmptyState;
import dev.jbaby.shadwick.components.SwIcon;
import dev.jbaby.shadwick.components.SwMessageInput;
import dev.jbaby.shadwick.components.SwMessageList;
import dev.sivalabs.helpdesk.assistant.control.AssistantService;
import dev.sivalabs.helpdesk.assistant.entity.ChatTurn;
import dev.sivalabs.helpdesk.assistant.entity.Conversation;
import dev.sivalabs.helpdesk.assistant.entity.TicketDraft;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import dev.sivalabs.helpdesk.tickets.boundary.TicketPage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.Fragment;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.jspecify.annotations.Nullable;

/**
 * The chat with the assistant, for every signed-in user. A question shows at once and is answered in the background,
 * while the conversation shows that an answer is being written; ADMIN and USER can create the tickets it drafts. The
 * conversation lives in the HTTP session, so the page reads it on every request instead of keeping it.
 */
public class AssistantPage extends HelpDeskPage {
    @SpringBean
    private AssistantService assistantService;

    private IModel<List<ChatTurn>> turns;

    public AssistantPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Assistant";
    }

    @Override
    protected String navigationPath() {
        return "/assistant";
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        // not loadable-detachable: sending a question changes the conversation in the middle of a request
        turns = () -> conversation().turns();
        var newConversation = newConversation(clear());
        var empty = empty();
        var messages = messages();
        add(card(introduction(), newConversation, empty, messages, question(messages, empty, newConversation)));
    }

    private Component card(Component... parts) {
        return new SwCard("card").add(parts);
    }

    private Component introduction() {
        return new Label(
                "introduction",
                () -> "Questions about community rules, amenities, maintenance and"
                        + " emergencies, answered from the community's documents."
                        + (assistantService.canCreateTickets(principal())
                                ? " Describe a problem and the assistant will draft a ticket for you to create."
                                : ""));
    }

    /** Once there is a conversation to forget. */
    private Component newConversation(Component clear) {
        return new Form<Void>("newConversation")
                .add(clear)
                .add(new VisibleWhen(turns.map(all -> !all.isEmpty())))
                .setOutputMarkupPlaceholderTag(true);
    }

    private Component clear() {
        return new Button("clear") {
            @Override
            public void onSubmit() {
                Conversation.clear(session());
                setResponsePage(AssistantPage.class);
            }
        }.add(new SwIcon("icon", "rotate-ccw"))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE).setSize(ButtonBehavior.Size.SMALL));
    }

    private Component empty() {
        return new SwEmptyState(
                        "empty",
                        "How can I help?",
                        "Try \"When is the swimming pool open?\" or \"How many pets can I keep?\"")
                .setIcon("message-circle")
                .setHeadingLevel(2)
                .add(new VisibleWhen(turns.map(List::isEmpty)))
                .setOutputMarkupPlaceholderTag(true);
    }

    /** The conversation as a chat: the user's questions at the end, the assistant's answers with their extras. */
    private Component messages() {
        return new SwMessageList<>(
                        "messages", turns, turn -> turn.isUser() ? "You" : "Assistant", ChatTurn::text, turn -> null)
                .setPresentation(MessageListBehavior.Presentation.CHAT)
                .setMine(ChatTurn::isUser)
                .setVariant(turn -> turn.error() ? MessageBehavior.Variant.ERROR : MessageBehavior.Variant.DEFAULT)
                .setRowKey(ChatTurn::id)
                .setActions(this::extras)
                .setPending(() -> conversation().isAnswering());
    }

    /** What an answer brings besides its text: the tickets it drafted and the sections it drew on. */
    private Component extras(String id, IModel<ChatTurn> turn) {
        var drafts = turn.map(ChatTurn::drafts);
        var sources = turn.map(ChatTurn::sources);
        return new Fragment(id, "extras", this)
                .add(drafts(drafts), sources(sources))
                .add(new VisibleWhen(
                        turn.map(t -> !t.drafts().isEmpty() || !t.sources().isEmpty())));
    }

    private Component drafts(IModel<List<TicketDraft>> drafts) {
        return new ListView<>("draft", drafts) {
            @Override
            protected void populateItem(ListItem<TicketDraft> row) {
                var draft = row.getModelObject();
                row.add(draftFields(draft), createForm(draft, create(draft)), viewTicket(draft));
            }
        };
    }

    private Component draftFields(TicketDraft draft) {
        return new SwDescriptionList("draftFields")
                .addItem("Title", Model.of(draft.title()))
                .addItem("Category", Model.of(draft.categoryName()))
                .addItem("Priority", Model.of(draft.priority().getLabel()))
                .addItem("Description", Model.of(draft.description()));
    }

    /** Until the draft's ticket is created. */
    private Component createForm(TicketDraft draft, Component create) {
        return new Form<Void>("createForm").add(create).setVisible(ticketOf(draft) == null);
    }

    private Component create(TicketDraft draft) {
        return new Button("create") {
            @Override
            public void onSubmit() {
                assistantService.createTicket(conversation(), draft.id(), principal());
                setResponsePage(AssistantPage.class);
            }
        }.add(new SwIcon("icon", "circle-plus")).add(Sw.Behaviors.button().setSize(ButtonBehavior.Size.SMALL));
    }

    /** Once the draft's ticket is created. */
    private Component viewTicket(TicketDraft draft) {
        var ticketId = ticketOf(draft);
        if (ticketId == null) {
            return new WebMarkupContainer("viewTicket").setVisible(false);
        }
        return new BookmarkablePageLink<Void>("viewTicket", TicketPage.class, TicketPage.parametersFor(ticketId))
                .add(new SwIcon("icon", "ticket"), new Label("label", "View ticket #" + ticketId))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.SECONDARY).setSize(ButtonBehavior.Size.SMALL));
    }

    private Component sources(IModel<List<String>> sources) {
        return new WebMarkupContainer("sources")
                .add(new ListView<>("source", sources) {
                    @Override
                    protected void populateItem(ListItem<String> item) {
                        item.add(new SwBadge("badge", item.getModel()).setVariant(BadgeBehavior.Variant.OUTLINE));
                    }
                })
                .add(new VisibleWhen(sources.map(all -> !all.isEmpty())));
    }

    /** The box for the question; sending it shows the question, the pending answer and the new state again. */
    private Component question(Component... updates) {
        var question = new SwMessageInput("question", text -> assistantService.ask(conversation(), text, principal()))
                .setLabel("Your question")
                .setPlaceholder("Ask about rules, amenities, maintenance...")
                .setMaxLength(AssistantService.MAX_QUESTION_LENGTH)
                .setUpdates(updates);
        // the use case's rules again, checked here so that a refused question stays in the box (Shadwick S10); the
        // box itself would drop a blank message silently, required it says "Type a question" (AssistantPage.properties)
        question.getBox().getInput().setRequired(true);
        return question;
    }

    private @Nullable Long ticketOf(TicketDraft draft) {
        return conversation().createdTickets().get(draft.id());
    }

    private Conversation conversation() {
        return Conversation.of(session());
    }

    private HttpSession session() {
        return ((HttpServletRequest) getRequest().getContainerRequest()).getSession();
    }
}
