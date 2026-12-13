package dev.sivalabs.helpdesk.shell.boundary;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.model.IModel;

/** A day as the lists show it, e.g. "13 Dec 2026", in the server's time zone and the user's language. */
public class DateLabel extends Label {
    private final Instant instant;

    public DateLabel(String id, Instant instant) {
        super(id);
        this.instant = instant;
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        setDefaultModel(IModel.of(() -> DateTimeFormatter.ofPattern("dd MMM yyyy", getLocale())
                .withZone(ZoneId.systemDefault())
                .format(instant)));
    }
}
