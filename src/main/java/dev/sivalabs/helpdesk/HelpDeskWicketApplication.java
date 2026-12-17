package dev.sivalabs.helpdesk;

import dev.jbaby.shadwick.Shadwick;
import dev.jbaby.shadwick.Skin;
import dev.jbaby.shadwick.Theme;
import dev.jbaby.shadwick.pages.SwAccessDeniedPage;
import dev.jbaby.shadwick.pages.SwInternalErrorPage;
import dev.jbaby.shadwick.pages.SwNotFoundPage;
import dev.sivalabs.helpdesk.analytics.boundary.AnalyticsPage;
import dev.sivalabs.helpdesk.assistant.boundary.AssistantPage;
import dev.sivalabs.helpdesk.home.boundary.HomePage;
import dev.sivalabs.helpdesk.home.boundary.LandingPage;
import dev.sivalabs.helpdesk.residents.boundary.AddResidentPage;
import dev.sivalabs.helpdesk.residents.boundary.ResidentsPage;
import dev.sivalabs.helpdesk.shell.boundary.LoginPage;
import dev.sivalabs.helpdesk.shell.boundary.PageMounts;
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
import java.util.List;
import org.apache.wicket.Page;
import org.apache.wicket.csp.CSPDirective;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.request.Url;
import org.apache.wicket.request.resource.UrlResourceReference;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The application's web pages: it mounts the slices' pages and installs Shadwick. The Wicket Spring Boot starter
 * registers it as Wicket's filter, injects Spring beans into its pages, answers exceptions that carry an HTTP status
 * with that status, and fits it to Spring Security. Requests no page or resource is mounted for (static files, the MCP
 * endpoint, the actuator, Spring Security's sign-in and sign-out) go on to Spring.
 */
@Component
public class HelpDeskWicketApplication extends WebApplication {

    /** Where the error pages are mounted, followed by the HTTP status. */
    static final String ERROR_PAGES = "/errors/";

    private final @Nullable String theme;
    private final Skin skin;
    private final List<PageMounts> pageMounts;

    public HelpDeskWicketApplication(
            @Value("${app.theme:#{null}}") @Nullable String theme,
            @Value("${app.skin:vega}") String skin,
            List<PageMounts> pageMounts) {
        this.theme = theme;
        this.skin = Skin.valueOf(skin.toUpperCase());
        this.pageMounts = pageMounts;
    }

    /** The landing page at {@code /}, which sends a signed-in user on to {@code /home}. */
    @Override
    public Class<? extends Page> getHomePage() {
        return LandingPage.class;
    }

    @Override
    protected void init() {
        super.init();
        getMarkupSettings().setStripWicketTags(true);
        // the application themes load their fonts from Google Fonts
        getCspSettings()
                .blocking()
                .add(CSPDirective.STYLE_SRC, "https://fonts.googleapis.com")
                .add(CSPDirective.FONT_SRC, "https://fonts.gstatic.com");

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
        // the components whose boundaries mount their own pages, so that this class doesn't depend on them
        pageMounts.forEach(mounts -> mounts.mount(this));
    }
}
