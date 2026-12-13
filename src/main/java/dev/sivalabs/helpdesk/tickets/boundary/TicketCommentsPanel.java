package dev.sivalabs.helpdesk.tickets.boundary;

import static dev.sivalabs.helpdesk.shell.boundary.SignedIn.principal;

import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.components.SwBadge;
import dev.jbaby.shadwick.components.SwCard;
import dev.sivalabs.helpdesk.shell.boundary.DateLabel;
import dev.sivalabs.helpdesk.shell.boundary.FieldErrors;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.SaveButton;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import dev.sivalabs.helpdesk.tickets.control.AddCommentCmd;
import dev.sivalabs.helpdesk.tickets.control.InvalidStatusTransitionException;
import dev.sivalabs.helpdesk.tickets.control.TicketService;
import dev.sivalabs.helpdesk.tickets.entity.CommentView;
import dev.sivalabs.helpdesk.tickets.entity.TicketDetails;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import dev.sivalabs.helpdesk.users.AccessPolicy;
import dev.sivalabs.helpdesk.users.AuthUtils;
import jakarta.validation.ConstraintViolationException;
import java.io.Serializable;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.GenericPanel;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.jspecify.annotations.Nullable;

/**
 * The ticket's comments, oldest first, and the form to add one, until the ticket is closed. The field is named like
 * {@link AddCommentCmd}'s content, so a rejected comment shows why next to it.
 */
class TicketCommentsPanel extends GenericPanel<TicketDetails> {

    @SpringBean
    private TicketService ticketService;

    @SpringBean
    private AccessPolicy accessPolicy;

    private IModel<List<CommentView>> comments;

    private IModel<NewComment> comment;

    TicketCommentsPanel(String id, IModel<TicketDetails> ticket) {
        super(id, ticket);
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        var ticket = getModelObject();
        comments = LoadableDetachableModel.of(() -> ticketService.findComments(ticket.id(), principal()));
        comment = new CompoundPropertyModel<>(new NewComment());
        add(card(heading(), noComments(), thread(), commentForm(ticket, content(), post()), closedNote(ticket)));
    }

    private Component card(Component... parts) {
        return new SwCard("card").add(parts);
    }

    private Component heading() {
        return new Label("heading", comments.map(all -> "Comments (" + all.size() + ")"));
    }

    private Component noComments() {
        return new Label("noComments", "No comments yet.").add(new VisibleWhen(comments.map(List::isEmpty)));
    }

    /** The comments, oldest first, those by the ticket's raiser marked. */
    private Component thread() {
        return new WebMarkupContainer("thread")
                .add(new ListView<>("comment", comments) {
                    @Override
                    protected void populateItem(ListItem<CommentView> item) {
                        var comment = item.getModelObject();
                        item.add(author(comment), byRaiser(comment), writtenAt(comment), text(comment));
                    }
                })
                .add(new VisibleWhen(comments.map(all -> !all.isEmpty())));
    }

    private Component author(CommentView comment) {
        return new Label("author", comment.authorName());
    }

    private Component byRaiser(CommentView comment) {
        return new SwBadge("byRaiser", "Raised the ticket", BadgeBehavior.Variant.OUTLINE)
                .setVisible(comment.byRaiser());
    }

    private Component writtenAt(CommentView comment) {
        return DateLabel.withTime("writtenAt", comment.createdAt());
    }

    private Component text(CommentView comment) {
        return new Label("text", comment.content());
    }

    /** For those who may comment, until the ticket is closed. */
    private Component commentForm(TicketDetails ticket, Component... fields) {
        return new Form<>("commentForm", comment) {
            @Override
            protected void onSubmit() {
                post(this, ticket.id());
            }
        }.add(fields)
                .setVisible(accessPolicy.canComment(principal(), ticket.createdBy(), ticket.assignedTo())
                        && ticket.status() != TicketStatus.CLOSED);
    }

    private Component content() {
        return Fields.textArea("content", "Add a comment").setPlaceholder("Share an update or ask a question.");
    }

    private Component post() {
        return new SaveButton("post");
    }

    private Component closedNote(TicketDetails ticket) {
        return new Label("closedNote", "This ticket is closed and takes no more comments.")
                .setVisible(ticket.status() == TicketStatus.CLOSED);
    }

    private void post(Form<?> form, long ticketId) {
        try {
            ticketService.addComment(
                    new AddCommentCmd(ticketId, AuthUtils.getCurrentUserIdOrThrow(), comment.getObject().content),
                    principal());
            getSession().success("Comment added");
        } catch (ConstraintViolationException rejection) {
            FieldErrors.show(form, rejection);
            return;
        } catch (InvalidStatusTransitionException e) {
            getSession().error(e.getMessage());
        }
        setResponsePage(TicketPage.class, TicketPage.parametersFor(ticketId));
    }

    /** What the form edits: the command's content. */
    static class NewComment implements Serializable {
        @Nullable
        String content;
    }
}
