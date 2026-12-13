package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.components.SwCard;
import dev.sivalabs.helpdesk.shell.boundary.Fields;
import dev.sivalabs.helpdesk.shell.boundary.SaveButton;
import dev.sivalabs.helpdesk.staff.boundary.StaffAPI;
import dev.sivalabs.helpdesk.staff.boundary.StaffDto;
import dev.sivalabs.helpdesk.tickets.control.InvalidAssigneeException;
import dev.sivalabs.helpdesk.tickets.control.InvalidStatusTransitionException;
import dev.sivalabs.helpdesk.tickets.control.TicketService;
import dev.sivalabs.helpdesk.tickets.entity.TicketDetails;
import java.io.Serializable;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.panel.GenericPanel;
import org.apache.wicket.model.CompoundPropertyModel;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.jspecify.annotations.Nullable;

/** Assigning the ticket by hand to any active staff member, even one outside its category (ADMIN). */
class TicketAssignmentPanel extends GenericPanel<TicketDetails> {

    @SpringBean
    private TicketService ticketService;

    @SpringBean
    private StaffAPI staffAPI;

    private IModel<List<StaffDto>> activeStaff;

    private IModel<Assignment> assignment;

    TicketAssignmentPanel(String id, IModel<TicketDetails> ticket) {
        super(id, ticket);
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        var ticket = getModelObject();
        activeStaff = LoadableDetachableModel.of(() ->
                staffAPI.findStaffMembers().stream().filter(StaffDto::active).toList());
        assignment = new CompoundPropertyModel<>(new Assignment(ticket.assignedTo()));
        add(card(heading(ticket), assignForm(ticket, staffId(), assign(ticket))));
    }

    private Component card(Component... parts) {
        return new SwCard("card").add(parts);
    }

    private Component heading(TicketDetails ticket) {
        return new Label("heading", ticket.assignedTo() == null ? "Assign ticket" : "Reassign ticket");
    }

    private Component assignForm(TicketDetails ticket, Component... fields) {
        return new Form<>("assignForm", assignment) {
            @Override
            protected void onSubmit() {
                assign(ticket.id(), assignment.getObject().staffId);
            }
        }.add(fields);
    }

    private Component staffId() {
        return Fields.select(
                        "staffId",
                        "Staff member",
                        activeStaff.map(
                                staff -> staff.stream().map(StaffDto::id).toList()),
                        new LambdaChoiceRenderer<Long>(this::nameOf, String::valueOf),
                        "Choose a staff member")
                .setRequired(true);
    }

    private Component assign(TicketDetails ticket) {
        return new SaveButton("assign")
                .add(new Label("assignLabel", ticket.assignedTo() == null ? "Assign" : "Reassign"));
    }

    private void assign(long ticketId, @Nullable Long staffId) {
        try {
            var changed = ticketService.assignTicket(ticketId, staffId);
            getSession()
                    .success(
                            changed
                                    ? "Ticket #" + ticketId + " assigned to " + nameOf(staffId)
                                    : "Ticket #" + ticketId + " is already assigned to " + nameOf(staffId));
        } catch (InvalidAssigneeException | InvalidStatusTransitionException e) {
            getSession().error(e.getMessage());
        }
        setResponsePage(TicketPage.class, TicketPage.parametersFor(ticketId));
    }

    private String nameOf(@Nullable Long staffId) {
        return activeStaff.getObject().stream()
                .filter(member -> member.id().equals(staffId))
                .map(StaffDto::name)
                .findFirst()
                .orElse("the staff member");
    }

    /** What the form edits: the staff member to assign. */
    static class Assignment implements Serializable {
        @Nullable
        Long staffId;

        Assignment(@Nullable Long staffId) {
            this.staffId = staffId;
        }
    }
}
