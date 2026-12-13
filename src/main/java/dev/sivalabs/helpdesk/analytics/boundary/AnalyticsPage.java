package dev.sivalabs.helpdesk.analytics.boundary;

import static dev.sivalabs.helpdesk.shell.boundary.SignedIn.principal;

import dev.jbaby.shadwick.behaviors.BadgeBehavior;
import dev.jbaby.shadwick.components.SwBadge;
import dev.jbaby.shadwick.components.SwLinkFilter;
import dev.jbaby.shadwick.components.SwStatCard;
import dev.jbaby.shadwick.components.SwTable;
import dev.jbaby.shadwick.components.ValueFormat;
import dev.jbaby.shadwick.components.chart.ChartSeries;
import dev.jbaby.shadwick.components.chart.SwChart;
import dev.sivalabs.helpdesk.analytics.control.AnalyticsService;
import dev.sivalabs.helpdesk.analytics.control.Dashboard;
import dev.sivalabs.helpdesk.analytics.control.Period;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import dev.sivalabs.helpdesk.tickets.boundary.CountByGroup;
import dev.sivalabs.helpdesk.tickets.boundary.DailyTicketFlow;
import dev.sivalabs.helpdesk.tickets.boundary.ResolutionTimes;
import dev.sivalabs.helpdesk.tickets.boundary.StaffPerformance;
import dev.sivalabs.helpdesk.users.AccessPolicy;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.LambdaChoiceRenderer;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.springframework.security.access.AccessDeniedException;

/** `view-analytics`, for ADMIN: the dashboard for the last 7, 30 or 90 days ({@code ?days=7}). */
public class AnalyticsPage extends HelpDeskPage {
    private static final String DAYS = "days";

    @SpringBean
    private AnalyticsService analyticsService;

    @SpringBean
    private AccessPolicy accessPolicy;

    private Period period;

    private IModel<Dashboard> dashboard;

    public AnalyticsPage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Analytics";
    }

    @Override
    protected String navigationPath() {
        return "/admin/analytics";
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        if (!accessPolicy.canViewAnalytics(principal())) {
            throw new AccessDeniedException("Only administrators can view analytics");
        }
        period = Period.ofDays(getPageParameters().get(DAYS).toOptionalString());
        // the period filter takes a missing or unknown period for its first one, 7 days, so name the default
        getPageParameters().set(DAYS, period.days());
        dashboard = LoadableDetachableModel.of(() -> analyticsService.dashboard(period));
        add(
                range(),
                period(),
                total(),
                active(),
                createdAndResolved(),
                averageResolution(),
                flow(),
                byStatus(),
                byPriority(),
                byCategory(),
                resolutionPeriod(),
                resolutionTable(priorities()),
                staffPeriod(),
                staffTable(staff(), noStaff()));
    }

    private Component range() {
        var day = DateTimeFormatter.ofPattern("dd MMM yyyy", getLocale());
        return new Label("range", dashboard.map(d -> day.format(d.from()) + " – " + day.format(d.to())));
    }

    private Component period() {
        return new SwLinkFilter<Period>("period", Model.ofList(List.of(Period.values())), DAYS)
                .setChoiceRenderer(
                        new LambdaChoiceRenderer<>(p -> "Last " + p.days() + " days", p -> String.valueOf(p.days())))
                .setLabel("Period");
    }

    private Component total() {
        return new SwStatCard("total", "All tickets", dashboard.map(Dashboard::total))
                .setValueFormat(ValueFormat.INTEGER)
                .setHeadingLevel(2);
    }

    private Component active() {
        return new SwStatCard("active", "Open or in progress", dashboard.map(Dashboard::active))
                .setValueFormat(ValueFormat.INTEGER)
                .setHeadingLevel(2);
    }

    private Component createdAndResolved() {
        return new SwStatCard(
                        "createdAndResolved",
                        inPeriod("Created / resolved"),
                        dashboard.map(d -> d.created() + " / " + d.resolved()))
                .setHeadingLevel(2);
    }

    private Component averageResolution() {
        return new SwStatCard(
                        "averageResolution",
                        inPeriod("Average resolution time"),
                        dashboard.map(
                                d -> Durations.humanize(d.resolutionTimes().average())))
                .setHeadingLevel(2);
    }

    /** Tickets created and resolved per day: days on the axis, dates in the tooltip and the data table. */
    private Component flow() {
        return new SwChart<DailyTicketFlow>("flow", dashboard.map(Dashboard::flow), DailyTicketFlow::date)
                .setTitle(inPeriod("Created vs. resolved per day"))
                .setCategoryHeader("Day")
                .setCategoryFormat(SwChart.CategoryFormat.DATE)
                .setAxisCategoryFormat(SwChart.CategoryFormat.DAY)
                .setValueFormat(ValueFormat.INTEGER)
                .addSeries(ChartSeries.<DailyTicketFlow>bar("Created", DailyTicketFlow::created)
                        .setBarRadius(2))
                .addSeries(ChartSeries.<DailyTicketFlow>bar("Resolved", DailyTicketFlow::resolved)
                        .setBarRadius(2));
    }

    private Component byStatus() {
        return breakdown(
                "byStatus",
                "Tickets by status",
                "Status",
                dashboard.map(d -> d.breakdowns().byStatus()),
                1);
    }

    private Component byPriority() {
        return breakdown(
                "byPriority",
                "Tickets by priority",
                "Priority",
                dashboard.map(d -> d.breakdowns().byPriority()),
                2);
    }

    private Component byCategory() {
        return breakdown(
                "byCategory",
                "Tickets by category",
                "Category",
                dashboard.map(d -> d.breakdowns().byCategory()),
                3);
    }

    /** One bar per group, in the colour of the chart palette's {@code color}. */
    private static Component breakdown(
            String id, String title, String groupHeader, IModel<List<CountByGroup>> groups, int color) {
        return new SwChart<CountByGroup>(id, groups, CountByGroup::label)
                .setTitle(title)
                .setCategoryHeader(groupHeader)
                .setValueFormat(ValueFormat.INTEGER)
                .setShowLegend(false)
                .addSeries(ChartSeries.<CountByGroup>bar("Tickets", CountByGroup::count)
                        .setColor(color)
                        .setBarRadius(4));
    }

    private Component resolutionPeriod() {
        return new Label("resolutionPeriod", inPeriod("Tickets resolved"));
    }

    private Component resolutionTable(Component priorities) {
        return new SwTable("resolutionTable").add(priorities);
    }

    private Component priorities() {
        return new ListView<>(
                "priorities", dashboard.map(d -> d.resolutionTimes().byPriority())) {
            @Override
            protected void populateItem(ListItem<ResolutionTimes.ByPriority> row) {
                var times = row.getModelObject();
                row.add(priority(times), priorityResolved(times), priorityAverage(times));
            }
        };
    }

    private static Component priority(ResolutionTimes.ByPriority times) {
        return new Label("priority", times.priority().getLabel());
    }

    private static Component priorityResolved(ResolutionTimes.ByPriority times) {
        return new Label("priorityResolved", times.resolvedCount());
    }

    private static Component priorityAverage(ResolutionTimes.ByPriority times) {
        return new Label("priorityAverage", Durations.humanize(times.average()));
    }

    private Component staffPeriod() {
        return new Label(
                "staffPeriod", () -> "Current workload; resolved tickets in the last " + period.days() + " days");
    }

    private Component staffTable(Component... rows) {
        return new SwTable("staffTable").add(rows);
    }

    private Component staff() {
        return new ListView<>("staff", dashboard.map(Dashboard::staff)) {
            @Override
            protected void populateItem(ListItem<StaffPerformance> row) {
                var member = row.getModelObject();
                row.add(
                        name(member),
                        inactive(member),
                        open(member),
                        inProgress(member),
                        workload(member),
                        resolved(member),
                        average(member));
            }
        };
    }

    private static Component name(StaffPerformance member) {
        return new Label("name", member.name());
    }

    private static Component inactive(StaffPerformance member) {
        return new SwBadge("inactive", "Inactive", BadgeBehavior.Variant.OUTLINE).setVisible(!member.active());
    }

    private static Component open(StaffPerformance member) {
        return new Label("open", member.open());
    }

    private static Component inProgress(StaffPerformance member) {
        return new Label("inProgress", member.inProgress());
    }

    private static Component workload(StaffPerformance member) {
        return new Label("workload", member.workload());
    }

    private static Component resolved(StaffPerformance member) {
        return new Label("resolved", member.resolvedInPeriod());
    }

    private static Component average(StaffPerformance member) {
        return new Label("average", Durations.humanize(member.averageResolutionTime()));
    }

    private Component noStaff() {
        return new WebMarkupContainer("noStaff")
                .add(new VisibleWhen(dashboard.map(d -> d.staff().isEmpty())));
    }

    /** The text followed by the period, e.g. "Tickets resolved, last 30 days". */
    private IModel<String> inPeriod(String text) {
        return () -> text + ", last " + period.days() + " days";
    }
}
