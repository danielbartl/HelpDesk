package dev.sivalabs.helpdesk.tickets.boundary;

import dev.jbaby.shadwick.components.SwDataTable;
import dev.jbaby.shadwick.components.TableQuery;
import dev.jbaby.shadwick.components.table.SwBadgeColumn;
import dev.jbaby.shadwick.components.table.SwDateColumn;
import dev.jbaby.shadwick.components.table.SwLinkColumn;
import dev.sivalabs.helpdesk.tickets.entity.TicketSummary;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.extensions.markup.html.repeater.data.grid.ICellPopulator;
import org.apache.wicket.extensions.markup.html.repeater.data.table.AbstractColumn;
import org.apache.wicket.extensions.markup.html.repeater.data.table.IColumn;
import org.apache.wicket.extensions.markup.html.repeater.data.table.LambdaColumn;
import org.apache.wicket.extensions.markup.html.repeater.util.SortableDataProvider;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.repeater.Item;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.danekja.java.util.function.serializable.SerializableFunction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * A list of tickets, {@value #PAGE_SIZE} to a page, sortable by number, title, creation and last update, each title
 * linking to the ticket. The page and the sort are in the address ({@code ?page=1&sort=title,asc}), so a list can be
 * bookmarked and Back works.
 */
class TicketTable extends SwDataTable<TicketSummary, String> {
    static final int PAGE_SIZE = 20;
    private static final String DAY_AND_TIME = "dd MMM yyyy, HH:mm";

    /** The columns only some lists show. */
    enum Column {
        RAISED_BY,
        ASSIGNED_TO
    }

    /**
     * @param tickets the page of tickets for a request, sorted as asked or, unsorted, as the slice lists them
     * @param noMatch what the table says when the user's filter leaves no ticket
     */
    TicketTable(
            String id,
            PageParameters parameters,
            SerializableFunction<Pageable, Page<TicketSummary>> tickets,
            String noMatch,
            Column... optional) {
        super(id, columns(Set.of(optional)), new Tickets(tickets), PAGE_SIZE);
        setQuery(new TableQuery(parameters));
        setLabel("Tickets");
        setPaginationLabel("Ticket pages");
        setEmptyState(emptyId -> new Label(emptyId, noMatch));
    }

    private static List<IColumn<TicketSummary, String>> columns(Set<Column> optional) {
        var columns = new ArrayList<IColumn<TicketSummary, String>>();
        columns.add(new LambdaColumn<>(Model.of("#"), "id", ticket -> "#" + ticket.id()));
        columns.add(SwLinkColumn.toPage(
                Model.of("Title"),
                "title",
                TicketSummary::title,
                TicketPage.class,
                ticket -> TicketPage.parametersFor(ticket.id())));
        columns.add(new LambdaColumn<>(Model.of("Category"), TicketSummary::categoryName));
        columns.add(new SwBadgeColumn<>(
                Model.of("Priority"),
                ticket -> ticket.priority().getLabel(),
                ticket -> PriorityBadge.variantOf(ticket.priority())));
        columns.add(new SwBadgeColumn<>(
                Model.of("Status"),
                ticket -> ticket.status().getLabel(),
                ticket -> StatusBadge.variantOf(ticket.status())));
        if (optional.contains(Column.RAISED_BY)) {
            columns.add(new LambdaColumn<>(Model.of("Raised by"), TicketSummary::creatorName));
        }
        if (optional.contains(Column.ASSIGNED_TO)) {
            columns.add(new AssigneeColumn());
        }
        columns.add(new SwDateColumn<TicketSummary, String>(Model.of("Created"), "createdAt", TicketSummary::createdAt)
                .setPattern(DAY_AND_TIME)
                .setZone(ZoneId.systemDefault()));
        columns.add(new SwDateColumn<TicketSummary, String>(
                        Model.of("Last updated"), "updatedAt", TicketSummary::lastUpdatedAt)
                .setPattern(DAY_AND_TIME)
                .setZone(ZoneId.systemDefault()));
        return columns;
    }

    /** The assignee's name, or a muted "Not yet assigned". */
    private static final class AssigneeColumn extends AbstractColumn<TicketSummary, String> {
        AssigneeColumn() {
            super(Model.of("Assigned to"));
        }

        @Override
        public void populateItem(Item<ICellPopulator<TicketSummary>> cell, String id, IModel<TicketSummary> row) {
            var assignee = row.getObject().assigneeName();
            var label = new Label(id, assignee == null ? "Not yet assigned" : assignee);
            if (assignee == null) {
                label.add(AttributeModifier.append("class", "muted"));
            }
            cell.add(label);
        }
    }

    /** Asks the slice for one page at a time, in the order the table's header chose. */
    private static final class Tickets extends SortableDataProvider<TicketSummary, String> {
        private final SerializableFunction<Pageable, Page<TicketSummary>> tickets;

        Tickets(SerializableFunction<Pageable, Page<TicketSummary>> tickets) {
            this.tickets = tickets;
        }

        @Override
        public Iterator<? extends TicketSummary> iterator(long first, long count) {
            return tickets.apply(PageRequest.of((int) (first / count), (int) count, sort()))
                    .iterator();
        }

        @Override
        public long size() {
            return tickets.apply(PageRequest.of(0, 1)).getTotalElements();
        }

        @Override
        public IModel<TicketSummary> model(TicketSummary ticket) {
            return Model.of(ticket);
        }

        private Sort sort() {
            var sort = getSort();
            if (sort == null) {
                return Sort.unsorted();
            }
            return Sort.by(sort.isAscending() ? Sort.Direction.ASC : Sort.Direction.DESC, sort.getProperty());
        }
    }
}
