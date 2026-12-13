package dev.sivalabs.helpdesk;

import dev.jbaby.shadwick.Shadwick;
import dev.jbaby.shadwick.Theme;
import dev.sivalabs.helpdesk.analytics.boundary.AnalyticsPage;
import dev.sivalabs.helpdesk.assistant.boundary.AssistantPage;
import dev.sivalabs.helpdesk.categories.boundary.CategoriesPage;
import dev.sivalabs.helpdesk.categories.boundary.CategoryFormPage;
import dev.sivalabs.helpdesk.residents.boundary.AddResidentPage;
import dev.sivalabs.helpdesk.residents.boundary.ResidentsPage;
import dev.sivalabs.helpdesk.staff.boundary.AddStaffMemberPage;
import dev.sivalabs.helpdesk.staff.boundary.EditStaffMemberPage;
import dev.sivalabs.helpdesk.staff.boundary.StaffPage;
import dev.sivalabs.helpdesk.tickets.boundary.AllTicketsPage;
import dev.sivalabs.helpdesk.tickets.boundary.AssignedTicketsPage;
import dev.sivalabs.helpdesk.tickets.boundary.EditTicketPage;
import dev.sivalabs.helpdesk.tickets.boundary.MyTicketsPage;
import dev.sivalabs.helpdesk.tickets.boundary.NewTicketPage;
import dev.sivalabs.helpdesk.tickets.boundary.TicketImageResource;
import dev.sivalabs.helpdesk.tickets.boundary.TicketPage;
import org.apache.wicket.Page;
import org.apache.wicket.RuntimeConfigurationType;
import org.apache.wicket.csp.CSPDirective;
import org.apache.wicket.protocol.http.ResourceIsolationRequestCycleListener;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.request.Url;
import org.apache.wicket.request.resource.UrlResourceReference;
import org.apache.wicket.spring.injection.annot.SpringComponentInjector;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationContext;

/**
 * The Wicket side of the application: it mounts the slices' pages and installs Shadwick. Pages that are still
 * Thymeleaf views are served by Spring MVC; {@link WicketConfig} sends only the mounted paths here.
 */
public class HelpDeskWicketApplication extends WebApplication {

    /** The paths Wicket serves; {@link WicketConfig} maps the filter to them. */
    static final String[] PATHS = {
        "/admin/analytics",
        "/admin/categories",
        "/admin/categories/*",
        "/admin/residents",
        "/admin/residents/*",
        "/admin/staff",
        "/admin/staff/*",
        "/assistant",
        "/tickets",
        "/tickets/*",
        "/wicket/*"
    };

    private final ApplicationContext applicationContext;
    private final @Nullable String theme;
    private final RuntimeConfigurationType configurationType;

    public HelpDeskWicketApplication(
            ApplicationContext applicationContext, @Nullable String theme, RuntimeConfigurationType configurationType) {
        this.applicationContext = applicationContext;
        this.theme = theme;
        this.configurationType = configurationType;
    }

    /** There is no Wicket home page yet: {@code /} and {@code /home} are still Spring MVC views. */
    @Override
    public Class<? extends Page> getHomePage() {
        return CategoriesPage.class;
    }

    @Override
    public RuntimeConfigurationType getConfigurationType() {
        return configurationType;
    }

    @Override
    protected void init() {
        super.init();
        getComponentInstantiationListeners().add(new SpringComponentInjector(this, applicationContext));
        getMarkupSettings().setStripWicketTags(true);
        setExceptionMapperProvider(HelpDeskExceptionMapper::new);
        // Wicket forms carry no Spring Security CSRF token; Wicket rejects cross-site requests itself
        getRequestCycleListeners().add(new ResourceIsolationRequestCycleListener());
        // the application themes load their fonts from Google Fonts
        getCspSettings()
                .blocking()
                .add(CSPDirective.STYLE_SRC, "https://fonts.googleapis.com")
                .add(CSPDirective.FONT_SRC, "https://fonts.gstatic.com");

        var shadwick = Shadwick.install(this);
        if (theme != null && !theme.isBlank()) {
            shadwick.setDefaultTheme(new Theme(
                    theme,
                    theme,
                    new UrlResourceReference(Url.parse("css/themes/" + theme + ".css")).setContextRelative(true)));
        }

        mountPage("/admin/analytics", AnalyticsPage.class);
        mountPage("/admin/categories", CategoriesPage.class);
        mountPage("/admin/categories/new", CategoryFormPage.class);
        mountPage("/admin/categories/${id}/edit", CategoryFormPage.class);
        mountPage("/admin/residents", ResidentsPage.class);
        mountPage("/admin/residents/new", AddResidentPage.class);
        mountPage("/admin/staff", StaffPage.class);
        mountPage("/admin/staff/new", AddStaffMemberPage.class);
        mountPage("/admin/staff/${id}/edit", EditStaffMemberPage.class);
        mountPage("/assistant", AssistantPage.class);
        mountPage("/tickets", AllTicketsPage.class);
        mountPage("/tickets/mine", MyTicketsPage.class);
        mountPage("/tickets/assigned", AssignedTicketsPage.class);
        mountPage("/tickets/new", NewTicketPage.class);
        mountPage("/tickets/${id}", TicketPage.class);
        mountPage("/tickets/${id}/edit", EditTicketPage.class);
        mountResource("/tickets/${id}/attachments/${attachmentId}", TicketImageResource.REFERENCE);
    }
}
