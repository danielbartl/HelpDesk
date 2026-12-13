package dev.sivalabs.helpdesk.shell.boundary;

import org.apache.wicket.markup.html.WebPage;

/**
 * Stands in for the page a sidebar entry leads to. Shadwick's menu entries name a page class, but the sidebar also
 * leads to pages that are still Thymeleaf views and to other slices' pages, which the shell must not depend on, so
 * every entry carries its path as the parameter {@code path} and {@link HelpDeskPage} renders a plain link to it.
 * Never instantiated.
 */
final class NavigationTarget extends WebPage {
    private NavigationTarget() {}
}
