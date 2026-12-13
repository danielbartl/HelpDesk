package dev.sivalabs.helpdesk.shell.boundary;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.model.IModel;

/**
 * A day as the lists show it, e.g. "13 Dec 2026", or with the time ({@link #withTime}), in the server's time zone
 * and the user's language.
 */
public class DateLabel extends Label {
    private static final String DAY = "dd MMM yyyy";
    private static final String DAY_AND_TIME = "dd MMM yyyy, HH:mm";

    private final Instant instant;
    private final String pattern;

    public DateLabel(String id, Instant instant) {
        this(id, instant, DAY);
    }

    private DateLabel(String id, Instant instant, String pattern) {
        super(id);
        this.instant = instant;
        this.pattern = pattern;
    }

    /** A day and time, e.g. "13 Dec 2026, 18:45". */
    public static DateLabel withTime(String id, Instant instant) {
        return new DateLabel(id, instant, DAY_AND_TIME);
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        setDefaultModel(IModel.of(() -> DateTimeFormatter.ofPattern(pattern, getLocale())
                .withZone(ZoneId.systemDefault())
                .format(instant)));
    }
}
