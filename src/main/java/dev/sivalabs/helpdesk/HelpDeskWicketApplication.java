package dev.sivalabs.helpdesk;

import dev.jbaby.shadwick.Shadwick;
import dev.jbaby.shadwick.Skin;
import dev.jbaby.shadwick.Theme;
import dev.jbaby.shadwick.pages.SwAccessDeniedPage;
import dev.jbaby.shadwick.pages.SwInternalErrorPage;
import dev.jbaby.shadwick.pages.SwNotFoundPage;
import dev.sivalabs.helpdesk.analytics.boundary.AnalyticsPage;
import dev.sivalabs.helpdesk.assistant.boundary.AssistantPage;
import dev.sivalabs.helpdesk.categories.boundary.CategoriesPage;
import dev.sivalabs.helpdesk.categories.boundary.CategoryFormPage;
import dev.sivalabs.helpdesk.home.boundary.HomePage;
import dev.sivalabs.helpdesk.home.boundary.LandingPage;
import dev.sivalabs.helpdesk.residents.boundary.AddResidentPage;
import dev.sivalabs.helpdesk.residents.boundary.ResidentsPage;
import dev.sivalabs.helpdesk.shell.boundary.LoginPage;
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
import org.apache.wicket.resource.loader.ClassStringResourceLoader;
import org.apache.wicket.spring.injection.annot.SpringComponentInjector;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationContext;

/**
 * The application's web pages: it mounts the slices' pages and installs Shadwick. {@link WicketConfig} sends only the
 * mounted paths here; static files, the MCP endpoint, the actuator and Spring Security's sign-in and sign-out are
 * served by Spring.
 */
public class HelpDeskWicketApplication extends WebApplication {

    /** The paths Wicket serves; {@link WicketConfig} maps the filter to them. */
    static final String[] PATHS = {
        "/",
        "/admin/analytics",
        "/admin/categories",
        "/admin/categories/*",
        "/admin/residents",
        "/admin/residents/*",
        "/admin/staff",
        "/admin/staff/*",
        "/assistant",
        "/errors/*",
        "/home",
        "/login",
        "/tickets",
        "/tickets/*",
        "/wicket/*"
    };

    /** Where the error pages are mounted, followed by the HTTP status. */
    static final String ERROR_PAGES = "/errors/";

    private final ApplicationContext applicationContext;
    private final @Nullable String theme;
    private final Skin skin;
    private final RuntimeConfigurationType configurationType;

    public HelpDeskWicketApplication(
            ApplicationContext applicationContext,
            @Nullable String theme,
            Skin skin,
            RuntimeConfigurationType configurationType) {
        this.applicationContext = applicationContext;
        this.theme = theme;
        this.skin = skin;
        this.configurationType = configurationType;
    }

    /** The landing page at {@code /}, which sends a signed-in user on to {@code /home}. */
    @Override
    public Class<? extends Page> getHomePage() {
        return LandingPage.class;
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

        // HelpDesk's wording of Shadwick's texts: a component's own properties come before the application's, so
        // these are looked up first (see ShadwickTexts.properties)
        getResourceSettings().getStringResourceLoaders().addFirst(new ClassStringResourceLoader(ShadwickTexts.class));

        var shadwick = Shadwick.install(this).setSkin(skin);
        if (theme != null && !theme.isBlank()) {
            shadwick.setDefaultTheme(new Theme(
                    theme,
                    theme,
                    new UrlResourceReference(Url.parse("css/themes/" + theme + ".css")).setContextRelative(true)));
        }

        mountPage("/home", HomePage.class);
        mountPage("/login", LoginPage.class);
        // the servlet container shows these for a 403, 404 or 500 (WicketConfig.errorPages)
        mountPage(ERROR_PAGES + "403", SwAccessDeniedPage.class);
        mountPage(ERROR_PAGES + "404", SwNotFoundPage.class);
        mountPage(ERROR_PAGES + "500", SwInternalErrorPage.class);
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
