package dev.sivalabs.helpdesk.tickets.entity;

import org.springframework.modulith.NamedInterface;

/** One bar of a breakdown: a group's key (an enum name or a category id), display label and ticket count. */
@NamedInterface("entity")
public record CountByGroup(String key, String label, long count) {}
