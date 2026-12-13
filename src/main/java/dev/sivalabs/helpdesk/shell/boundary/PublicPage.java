package dev.sivalabs.helpdesk.shell.boundary;

import dev.jbaby.shadwick.Sw;
import dev.jbaby.shadwick.behaviors.ButtonBehavior;
import dev.jbaby.shadwick.behaviors.ModeBehavior;
import dev.jbaby.shadwick.components.SwIcon;
import dev.jbaby.shadwick.components.SwModeToggle;
import dev.jbaby.shadwick.components.SwSiteHeader;
import dev.jbaby.shadwick.components.SwSkipLink;
import org.apache.wicket.Component;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.markup.html.TransparentWebMarkupContainer;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.BookmarkablePageLink;
import org.apache.wicket.markup.html.link.ExternalLink;
import org.apache.wicket.request.Url;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.request.resource.UrlResourceReference;

/**
 * The layout of the pages for visitors, the landing and sign-in pages: a header with the application's name, the
 * light or dark mode and a Sign in link, above the page's own content.
 */
public abstract class PublicPage extends WebPage {
    private static final String APP_NAME = "HelpDesk";

    protected PublicPage(PageParameters parameters) {
        super(parameters);
    }

    /** The page's title in the browser's tab. */
    protected abstract String title();

    @Override
    protected void onInitialize() {
        super.onInitialize();
        add(html(), pageTitle(), skip(), header(brand(), mode(), signIn()));
    }

    private Component html() {
        return new TransparentWebMarkupContainer("html").add(new ModeBehavior());
    }

    private Component pageTitle() {
        return new Label("pageTitle", title() + " - " + APP_NAME);
    }

    private Component skip() {
        return new SwSkipLink("skip", "main");
    }

    private Component header(Component... parts) {
        return new SwSiteHeader("header").add(parts);
    }

    private Component brand() {
        return new BookmarkablePageLink<Void>("brand", getApplication().getHomePage())
                .add(new SwIcon("logo", "life-buoy"))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.GHOST));
    }

    private Component mode() {
        return new SwModeToggle("mode").setVariant(ButtonBehavior.Variant.GHOST);
    }

    private Component signIn() {
        return new ExternalLink("signIn", url("/login"))
                .add(Sw.Behaviors.button(ButtonBehavior.Variant.OUTLINE).setSize(ButtonBehavior.Size.SMALL))
                .setVisible(!SignedIn.isSignedIn());
    }

    @Override
    public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(CssHeaderItem.forReference(
                new UrlResourceReference(Url.parse("css/styles.css")).setContextRelative(true)));
    }

    protected static String url(String contextRelativePath) {
        return RequestCycle.get().getUrlRenderer().renderContextRelativeUrl(contextRelativePath);
    }
}
