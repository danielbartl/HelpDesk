package dev.sivalabs.helpdesk.shell.boundary;

import org.apache.wicket.protocol.http.WebApplication;

/**
 * A component's pages and where they live. Each component's boundary contributes one as a Spring bean and the Wicket
 * application mounts them all, so that the application doesn't depend on any component's pages.
 */
@FunctionalInterface
public interface PageMounts {
    void mount(WebApplication application);
}
