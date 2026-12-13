package dev.sivalabs.helpdesk.analytics.boundary;

import java.time.Duration;
import org.jspecify.annotations.Nullable;

/** Durations as the dashboard shows them (R6.1). */
public final class Durations {
    private Durations() {}

    /** "2d 4h", "3h 15m" or "45m"; a duration under a minute is "1m", and none is "—". */
    public static String humanize(@Nullable Duration duration) {
        if (duration == null) {
            return "—";
        }
        long days = duration.toDays();
        long hours = duration.toHoursPart();
        long minutes = duration.toMinutesPart();
        if (days > 0) {
            return days + "d " + hours + "h";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        return Math.max(minutes, duration.isZero() ? 0 : 1) + "m";
    }
}
