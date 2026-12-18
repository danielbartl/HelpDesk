package dev.sivalabs.helpdesk.tickets.entity;

import java.io.Serializable;
import org.jspecify.annotations.Nullable;

/**
 * Which part of a ticket list to show: page {@code page} (from 0) of {@code size} tickets, sorted by one of the
 * list's columns or, without one, newest first.
 */
public record TicketRange(int page, int size, @Nullable String sortBy, boolean ascending) implements Serializable {

    /** The first {@code size} tickets, newest first. */
    public static TicketRange first(int size) {
        return new TicketRange(0, size, null, false);
    }
}
