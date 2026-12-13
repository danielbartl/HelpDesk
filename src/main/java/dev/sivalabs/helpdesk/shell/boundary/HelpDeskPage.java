package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.behaviors.SidebarBehavior;
import dev.jbaby.shadwick.components.MenuItem;
import dev.jbaby.shadwick.components.SwAppLayout;
import dev.jbaby.shadwick.components.SwBreadcrumb;
import dev.jbaby.shadwick.components.SwFeedbackPanel;
import dev.jbaby.shadwick.components.SwUserMenu;
import dev.sivalabs.helpdesk.shared.ResourceNotFoundException;
import dev.sivalabs.helpdesk.users.AccessPolicy;
import dev.sivalabs.helpdesk.users.SecurityUser;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.apache.wicket.Component;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.AbstractLink;
import org.apache.wicket.markup.html.link.ExternalLink;
import org.apache.wicket.markup.html.panel.Fragment;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.model.Model;
import org.apache.wicket.request.Url;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.request.resource.UrlResourceReference;
import org.apache.wicket.spring.injection.annot.SpringBean;
import org.apache.wicket.util.string.StringValueConversionException;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;

/**
 * The application shell every page extends: the sidebar with the navigation the user's role allows, the breadcrumb,
 * the account menu, the page heading and the messages left by the last action. It does what
 * {@code templates/layout/main.html} does for the Thymeleaf pages, with Shadwick's {@link SwAppLayout}.
 */
public abstract class HelpDeskPage extends SwAppLayout {
    private static final String APP_NAME = "HelpDesk";

    @SpringBean
    private AccessPolicy accessPolicy;

    protected HelpDeskPage(PageParameters parameters) {
        super(parameters);
    }

    /** The page's heading and the breadcrumb's last level. */
    protected abstract String title();

    /** The sidebar entry this page belongs to, as its context-relative path, e.g. {@code /admin/categories}. */
    protected abstract String navigationPath();

    /** The levels above this page, from the top. */
    protected List<Crumb> breadcrumb() {
        return List.of(Crumb.HOME);
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        add(feedback(), heading());
    }

    /** The page's {@code id} parameter; one that is missing or not a number is not found, like an unknown id. */
    protected long idParameter() {
        try {
            return getPageParameters().get("id").toLong();
        } catch (StringValueConversionException e) {
            throw new ResourceNotFoundException("No such page: " + getPageParameters());
        }
    }

    private Component feedback() {
        return new SwFeedbackPanel("feedback");
    }

    private Component heading() {
        return new Label("title", this::title);
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(CssHeaderItem.forReference(
                new UrlResourceReference(Url.parse("css/styles.css")).setContextRelative(true)));
    }

    @Override
    protected IModel<String> appNameModel() {
        return Model.of(APP_NAME);
    }

    @Override
    protected IModel<String> appTitleModel() {
        return () -> title() + " - " + APP_NAME;
    }

    @Override
    protected SidebarBehavior.Variant sidebarVariant() {
        return SidebarBehavior.Variant.INSET;
    }

    @Override
    protected boolean sidebarGroupsOpen() {
        return true;
    }

    @Override
    protected IModel<List<MenuItem>> sidebarMenuItemsModel() {
        return LoadableDetachableModel.of(this::navigation);
    }

    private List<MenuItem> navigation() {
        Object principal = principal();
        List<MenuItem> platform = new ArrayList<>();
        platform.add(entry("Home", "/home", "house"));
        addIf(platform, accessPolicy::canViewAllTickets, principal, entry("All Tickets", "/tickets", "ticket"));
        addIf(platform, accessPolicy::canViewOwnTickets, principal, entry("My Tickets", "/tickets/mine", "ticket"));
        addIf(
                platform,
                accessPolicy::canViewAssignedTickets,
                principal,
                entry("Assigned to Me", "/tickets/assigned", "clipboard-list"));
        addIf(platform, accessPolicy::canCreateTicket, principal, entry("New Ticket", "/tickets/new", "circle-plus"));
        platform.add(entry("Assistant", "/assistant", "message-circle"));

        List<MenuItem> groups = new ArrayList<>();
        groups.add(MenuItem.group("Platform", platform.toArray(MenuItem[]::new)));
        if (accessPolicy.canManageUsers(principal)) {
            List<MenuItem> admin = new ArrayList<>();
            addIf(
                    admin,
                    accessPolicy::canViewAnalytics,
                    principal,
                    entry("Analytics", "/admin/analytics", "chart-column"));
            addIf(
                    admin,
                    accessPolicy::canManageCategories,
                    principal,
                    entry("Categories", "/admin/categories", "tags"));
            admin.add(entry("Residents", "/admin/residents", "users"));
            admin.add(entry("Staff", "/admin/staff", "hard-hat"));
            groups.add(MenuItem.group("Administration", admin.toArray(MenuItem[]::new)));
        }
        return groups;
    }

    private static void addIf(List<MenuItem> items, Predicate<Object> allowed, Object principal, MenuItem item) {
        if (allowed.test(principal)) {
            items.add(item);
        }
    }

    private static MenuItem entry(String label, String path, String icon) {
        return MenuItem.of(label, NavigationTarget.class, new PageParameters().set("path", path))
                .withIcon(icon);
    }

    private static String pathOf(MenuItem item) {
        return item.parameters().get("path").toString();
    }

    @Override
    protected AbstractLink newMenuLink(String id, MenuItem item) {
        return new ExternalLink(id, url(pathOf(item)));
    }

    @Override
    protected boolean isCurrentPage(MenuItem item) {
        return item.pageClass() == NavigationTarget.class && pathOf(item).equals(navigationPath());
    }

    @Override
    protected Component newTopNavStart(String id) {
        Fragment start = new Fragment(id, "breadcrumbStart", this);
        start.add(SwBreadcrumb.of(
                        "breadcrumb",
                        Model.ofList(breadcrumb()),
                        (item, crumb) -> item.add(
                                new ExternalLink("link", url(crumb.path())).add(new Label("label", crumb.label()))))
                .setCurrent(title()));
        return start;
    }

    @Override
    protected Component newSidebarFooter(String id) {
        return new SwUserMenu(id, () -> currentUser().name())
                .setDetail(() -> currentUser().email())
                .setSignOutUrl("/logout")
                .setSignOutFields(() -> csrfFields());
    }

    /** Spring Security's CSRF token for this request, posted with the sign-out form. */
    private Map<String, String> csrfFields() {
        var request = (HttpServletRequest) getRequest().getContainerRequest();
        var token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        return token == null ? Map.of() : Map.of(token.getParameterName(), token.getToken());
    }

    private static String url(String contextRelativePath) {
        return RequestCycle.get().getUrlRenderer().renderContextRelativeUrl(contextRelativePath);
    }

    /** The signed-in user, as Spring Security holds them: what {@code AccessPolicy} and the services take. */
    protected static @Nullable Object principal() {
        return SignedIn.principal();
    }

    private static Account currentUser() {
        if (principal() instanceof SecurityUser user) {
            return new Account(user.getName(), user.getUsername());
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return new Account(authentication == null ? null : authentication.getName(), null);
    }

    private record Account(@Nullable String name, @Nullable String email) {}
}
