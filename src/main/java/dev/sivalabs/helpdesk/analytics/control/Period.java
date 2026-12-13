package dev.sivalabs.helpdesk.analytics.control;

import java.time.LocalDate;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/** The periods the dashboard reports on: the last 7, 30 or 90 days up to today. */
public enum Period {
    LAST_7_DAYS(7),
    LAST_30_DAYS(30),
    LAST_90_DAYS(90);

    /** The period when none, or one that isn't offered, is asked for. */
    public static final Period DEFAULT = LAST_30_DAYS;

    private final int days;

    Period(int days) {
        this.days = days;
    }

    public int days() {
        return days;
    }

    /** The period with this many days, as the page's {@code days} parameter gives it; {@link #DEFAULT} otherwise. */
    public static Period ofDays(@Nullable String days) {
        return Arrays.stream(values())
                .filter(p -> String.valueOf(p.days).equals(days))
                .findFirst()
                .orElse(DEFAULT);
    }

    /** The first day of the period that ends on {@code today}. */
    public LocalDate from(LocalDate today) {
        return today.minusDays(days - 1L);
    }
}
