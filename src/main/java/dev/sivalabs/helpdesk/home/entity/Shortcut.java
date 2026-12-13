package dev.sivalabs.helpdesk.home.entity;

import java.io.Serializable;

/**
 * A home page shortcut: a link to a common action, with a Lucide icon and a one-line description.
 *
 * @param path the context-relative address it leads to, with its query
 */
public record Shortcut(String title, String description, String path, String icon) implements Serializable {}
