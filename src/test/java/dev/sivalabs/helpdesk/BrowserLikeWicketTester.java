package dev.sivalabs.helpdesk;

import dev.jbaby.shadwick.Skin;
import org.apache.wicket.RuntimeConfigurationType;
import org.apache.wicket.protocol.http.mock.MockHttpServletRequest;
import org.apache.wicket.request.IRequestHandler;
import org.apache.wicket.util.tester.WicketTester;
import org.springframework.context.ApplicationContext;

/**
 * A {@link WicketTester} running the application's own Wicket pages in the Spring context, whose requests look like a
 * browser's: each carries the Fetch Metadata header a browser adds to a request from the application's own pages.
 * Without it, Wicket's resource isolation check refuses every form submission as possibly cross-site.
 */
public class BrowserLikeWicketTester extends WicketTester {

    public BrowserLikeWicketTester(ApplicationContext applicationContext) {
        super(new HelpDeskWicketApplication(
                applicationContext, "siva", Skin.VEGA, RuntimeConfigurationType.DEVELOPMENT));
    }

    @Override
    protected boolean processRequest(
            MockHttpServletRequest forcedRequest, IRequestHandler forcedRequestHandler, boolean redirect) {
        var request = forcedRequest != null ? forcedRequest : getRequest();
        // lower case: the mock request, unlike a servlet container, matches header names case-sensitively
        request.setHeader("sec-fetch-site", "same-origin");
        return super.processRequest(forcedRequest, forcedRequestHandler, redirect);
    }
}
