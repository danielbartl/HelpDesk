package dev.sivalabs.helpdesk.tickets.boundary;

import static dev.sivalabs.helpdesk.shell.boundary.SignedIn.principal;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.AttachmentBehavior;
import dev.jbaby.shadwick.behaviors.AttachmentGroupBehavior;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.components.SwAttachment;
import dev.jbaby.shadwick.components.SwAttachmentGroup;
import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwIcon;
import dev.sivalabs.helpdesk.shell.boundary.DateLabel;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import dev.sivalabs.helpdesk.tickets.control.InvalidStatusTransitionException;
import dev.sivalabs.helpdesk.tickets.control.TicketService;
import dev.sivalabs.helpdesk.tickets.entity.AttachmentView;
import dev.sivalabs.helpdesk.tickets.entity.TicketDetails;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import dev.sivalabs.helpdesk.users.AccessPolicy;
import java.util.List;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Button;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.GenericPanel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.spring.injection.annot.SpringBean;

/** The ticket itself: what it is about, its images, where it stands, and the moves the user may make on it. */
class TicketDetailsPanel extends GenericPanel<TicketDetails> {

    @SpringBean
    private TicketService ticketService;

    @SpringBean
    private AccessPolicy accessPolicy;

    private IModel<List<AttachmentView>> attachments;

    TicketDetailsPanel(String id, IModel<TicketDetails> ticket) {
        super(id, ticket);
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        var ticket = getModelObject();
        attachments = LoadableDetachableModel.of(() -> ticketService.findAttachments(ticket.id(), principal()));
        add(card(
                ticketTitle(ticket),
                number(ticket),
                category(ticket),
                status(ticket),
                priority(ticket),
                edit(ticket),
                description(ticket),
                images(imagesHeading(), gallery(ticket)),
                meta(
                        metaStatus(ticket),
                        metaPriority(ticket),
                        metaCategory(ticket),
                        raisedBy(ticket),
                        assignedTo(ticket),
                        createdAt(ticket),
                        updatedAt(ticket),
                        resolved(ticket),
                        closed(ticket)),
                moves(ticket)));
    }

    private Component card(Component... parts) {
        return new SwCard("card").add(parts);
    }

    private Component ticketTitle(TicketDetails ticket) {
        return new Label("ticketTitle", ticket.title());
    }

    private Component number(TicketDetails ticket) {
        return new Label("number", "#" + ticket.id());
    }

    private Component category(TicketDetails ticket) {
        return new Label("category", ticket.categoryName());
    }

    private Component status(TicketDetails ticket) {
        return new StatusBadge("status", ticket.status());
    }

    private Component priority(TicketDetails ticket) {
        return new PriorityBadge("priority", ticket.priority().getLabel() + " priority", ticket.priority());
    }

    private Component edit(TicketDetails ticket) {
        return new BookmarkablePageLink<Void>("edit", EditTicketPage.class, TicketPage.parametersFor(ticket.id()))
                .add(new SwIcon("icon", "pencil"))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE).setSize(ButtonBehavior.Size.SMALL))
                .setVisible(accessPolicy.canUpdateTicketDetails(principal()));
    }

    private Component description(TicketDetails ticket) {
        return new Label("description", ticket.description());
    }

    private Component images(Component... parts) {
        return new WebMarkupContainer("images").add(parts).add(new VisibleWhen(attachments.map(all -> !all.isEmpty())));
    }

    private Component imagesHeading() {
        return new Label("imagesHeading", attachments.map(all -> "Images (" + all.size() + ")"));
    }

    /** The images as cards with a thumbnail, each opening the full image. */
    private Component gallery(TicketDetails ticket) {
        return new SwAttachmentGroup("gallery")
                .setLayout(AttachmentGroupBehavior.Layout.GRID)
                .setLabel("Ticket images")
                .add(new ListView<>("image", attachments) {
                    @Override
                    protected void populateItem(ListItem<AttachmentView> item) {
                        var image = item.getModelObject();
                        var url = urlFor(
                                        TicketImageResource.REFERENCE,
                                        TicketImageResource.parametersFor(ticket.id(), image.id()))
                                .toString();
                        item.add(new SwAttachment("attachment", image.fileName())
                                .setDescription(image.displaySize())
                                .setImageUrl(url)
                                .setOrientation(AttachmentBehavior.Orientation.VERTICAL)
                                .setFullWidth(true)
                                .setLink(url, "Open " + image.fileName()));
                        item.setRenderBodyOnly(true);
                    }
                });
    }

    private Component meta(Component... items) {
        return new WebMarkupContainer("meta").add(items);
    }

    private Component metaStatus(TicketDetails ticket) {
        return new Label("metaStatus", ticket.status().getLabel());
    }

    private Component metaPriority(TicketDetails ticket) {
        return new Label("metaPriority", ticket.priority().getLabel());
    }

    private Component metaCategory(TicketDetails ticket) {
        return new Label("metaCategory", ticket.categoryName());
    }

    private Component raisedBy(TicketDetails ticket) {
        return new Label("raisedBy", ticket.creatorName());
    }

    private Component assignedTo(TicketDetails ticket) {
        var assignee = ticket.assigneeName();
        var label = new Label("assignedTo", assignee == null ? "Not yet assigned" : assignee);
        return assignee == null ? label.add(AttributeModifier.append("class", "muted")) : label;
    }

    private Component createdAt(TicketDetails ticket) {
        return DateLabel.withTime("createdAt", ticket.createdAt());
    }

    private Component updatedAt(TicketDetails ticket) {
        return DateLabel.withTime("updatedAt", ticket.lastUpdatedAt());
    }

    private Component resolved(TicketDetails ticket) {
        var resolved = new WebMarkupContainer("resolved");
        return ticket.resolvedAt() == null
                ? resolved.setVisible(false)
                : resolved.add(DateLabel.withTime("resolvedAt", ticket.resolvedAt()));
    }

    private Component closed(TicketDetails ticket) {
        var closed = new WebMarkupContainer("closed");
        return ticket.closedAt() == null
                ? closed.setVisible(false)
                : closed.add(DateLabel.withTime("closedAt", ticket.closedAt()));
    }

    /**
     * One button per next status, the usual next step first, for the assigned staff member and ADMIN. Each remembers
     * the status the user saw, so a ticket someone else moved meanwhile is not moved again blindly (R5.5).
     */
    private Component moves(TicketDetails ticket) {
        var seen = ticket.status();
        var footer = new WebMarkupContainer("moves");
        footer.add(new ListView<>("move", seen.nextStatuses()) {
            @Override
            protected void populateItem(ListItem<TicketStatus> item) {
                var target = item.getModelObject();
                var button = new Button("moveButton") {
                    @Override
                    public void onSubmit() {
                        move(ticket.id(), seen, target);
                    }
                };
                button.add(Sw.Behaviors.button(
                        item.getIndex() == 0 ? ButtonBehavior.Variant.DEFAULT : ButtonBehavior.Variant.OUTLINE));
                button.add(new Label("moveLabel", moveLabel(seen, target)));
                item.add(new Form<Void>("moveForm").add(button));
            }
        });
        return footer.setVisible(accessPolicy.canUpdateTicketStatus(principal(), ticket.assignedTo())
                && !seen.nextStatuses().isEmpty());
    }

    private void move(long ticketId, TicketStatus from, TicketStatus to) {
        try {
            ticketService.changeStatus(ticketId, from, to, principal());
            getSession().success("Ticket #" + ticketId + " moved to " + to.getLabel());
        } catch (InvalidStatusTransitionException e) {
            getSession().error(e.getMessage());
        }
        setResponsePage(TicketPage.class, TicketPage.parametersFor(ticketId));
    }

    static String moveLabel(TicketStatus from, TicketStatus to) {
        return switch (to) {
            case IN_PROGRESS -> from == TicketStatus.OPEN ? "Start work" : "Reopen";
            case RESOLVED -> "Mark resolved";
            case CLOSED -> "Close ticket";
            case OPEN -> "Move back to Open";
        };
    }
}
