package dev.sivalabs.helpdesk.shell.boundary;

import java.io.Serializable;

/** One level of the breadcrumb above the current page: its label and its context-relative path. */
public record Crumb(String label, String path) implements Serializable {
    public static final Crumb HOME = new Crumb("Home", "/home");
}
