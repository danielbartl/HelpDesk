package dev.sivalabs.helpdesk.analytics.control;

import dev.sivalabs.helpdesk.tickets.boundary.CountByGroup;
import dev.sivalabs.helpdesk.tickets.boundary.DailyTicketFlow;
import dev.sivalabs.helpdesk.tickets.boundary.ResolutionTimes;
import dev.sivalabs.helpdesk.tickets.boundary.StaffPerformance;
import dev.sivalabs.helpdesk.tickets.boundary.TicketBreakdowns;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatus;
import java.time.LocalDate;
import java.util.List;

/** Everything the analytics page shows for one period, from {@code from} to {@code to} inclusive. */
public record Dashboard(
        Period period,
        LocalDate from,
        LocalDate to,
        TicketBreakdowns breakdowns,
        List<DailyTicketFlow> flow,
        ResolutionTimes resolutionTimes,
        List<StaffPerformance> staff) {

    /** Every ticket, whenever it was created. */
    public long total() {
        return breakdowns.total();
    }

    /** The tickets someone still has to work on: OPEN or IN_PROGRESS. */
    public long active() {
        return breakdowns.byStatus().stream()
                .filter(g ->
                        g.key().equals(TicketStatus.OPEN.name()) || g.key().equals(TicketStatus.IN_PROGRESS.name()))
                .mapToLong(CountByGroup::count)
                .sum();
    }

    /** The tickets created in the period. */
    public long created() {
        return flow.stream().mapToLong(DailyTicketFlow::created).sum();
    }

    /** The tickets resolved in the period. */
    public long resolved() {
        return resolutionTimes.resolvedCount();
    }
}
