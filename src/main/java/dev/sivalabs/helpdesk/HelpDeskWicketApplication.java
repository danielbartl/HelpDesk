package dev.sivalabs.helpdesk;

import dev.jbaby.shadwick.Shadwick;
import dev.jbaby.shadwick.Skin;
import dev.jbaby.shadwick.Theme;
import dev.jbaby.shadwick.pages.SwAccessDeniedPage;
import dev.jbaby.shadwick.pages.SwInternalErrorPage;
import dev.jbaby.shadwick.pages.SwNotFoundPage;
import dev.sivalabs.helpdesk.home.boundary.LandingPage;
import org.apache.wicket.Page;
import org.apache.wicket.csp.CSPDirective;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.request.Url;
import org.apache.wicket.request.resource.UrlResourceReference;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The application's web pages: it installs Shadwick and mounts the error pages. Each business component's boundary
 * mounts its own pages with a {@code WicketMounts} bean, which the fullstack4j starter calls. The Wicket Spring Boot
 * starter registers it as Wicket's filter, injects Spring beans into its pages, answers exceptions that carry an HTTP status
 * with that status, and fits it to Spring Security. Requests no page or resource is mounted for (static files, the MCP
 * endpoint, the actuator, Spring Security's sign-in and sign-out) go on to Spring.
 */
@Component
public class HelpDeskWicketApplication extends WebApplication {

    /** Where the error pages are mounted, followed by the HTTP status. */
    static final String ERROR_PAGES = "/errors/";

    private final @Nullable String theme;
    private final Skin skin;

    public HelpDeskWicketApplication(
            @Value("${app.theme:#{null}}") @Nullable String theme, @Value("${app.skin:siva}") String skin) {
        this.theme = theme;
        this.skin = Skin.valueOf(skin.toUpperCase());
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
        // the themes aurora, fern and orchard load their fonts from Google Fonts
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

        // the servlet container shows these for a 403, 404 or 500 (WicketConfig.errorPages)
        mountPage(ERROR_PAGES + "403", SwAccessDeniedPage.class);
        mountPage(ERROR_PAGES + "404", SwNotFoundPage.class);
        mountPage(ERROR_PAGES + "500", SwInternalErrorPage.class);
    }
}
