package dev.sivalabs.helpdesk.home.boundary;

import dev.jbaby.shadwick.behaviors.CardBehavior;
import dev.jbaby.shadwick.components.SwCard;
import dev.jbaby.shadwick.components.SwIcon;
import dev.sivalabs.helpdesk.home.control.ShortcutService;
import dev.sivalabs.helpdesk.home.entity.Shortcut;
import dev.sivalabs.helpdesk.shell.boundary.Crumb;
import dev.sivalabs.helpdesk.shell.boundary.HelpDeskPage;
import dev.sivalabs.helpdesk.shell.boundary.SignedIn;
import dev.sivalabs.helpdesk.shell.boundary.VisibleWhen;
import java.util.List;
import org.apache.wicket.Component;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.link.ExternalLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.model.IModel;
import org.apache.wicket.model.LoadableDetachableModel;
import org.apache.wicket.request.cycle.RequestCycle;
import org.apache.wicket.request.mapper.parameter.PageParameters;
import org.apache.wicket.spring.injection.annot.SpringBean;

/** The signed-in user's starting point: a welcome and shortcuts to the common actions of their role. */
public class HomePage extends HelpDeskPage {

    @SpringBean
    private ShortcutService shortcutService;

    public HomePage(PageParameters parameters) {
        super(parameters);
    }

    @Override
    protected String title() {
        return "Home";
    }

    @Override
    protected String navigationPath() {
        return "/home";
    }

    /** Home is the top of the breadcrumb. */
    @Override
    protected List<Crumb> breadcrumb() {
        return List.of();
    }

    @Override
    protected void onInitialize() {
        super.onInitialize();
        IModel<List<Shortcut>> shortcuts = LoadableDetachableModel.of(() -> shortcutService.shortcutsFor(principal()));
        add(welcome(), shortcutsSection(shortcuts, shortcutList(shortcuts)));
    }

    private Component welcome() {
        return new Label("welcome", () -> "Welcome back, " + SignedIn.name() + ".");
    }

    private Component shortcutsSection(IModel<List<Shortcut>> shortcuts, Component list) {
        return new WebMarkupContainer("shortcuts").add(list).add(new VisibleWhen(shortcuts.map(all -> !all.isEmpty())));
    }

    private Component shortcutList(IModel<List<Shortcut>> shortcuts) {
        return new ListView<>("shortcut", shortcuts) {
            @Override
            protected void populateItem(ListItem<Shortcut> item) {
                var shortcut = item.getModelObject();
                item.add(link(shortcut, card(icon(shortcut), shortcutTitle(shortcut), description(shortcut))));
            }
        };
    }

    private Component link(Shortcut shortcut, Component card) {
        return new ExternalLink("link", RequestCycle.get().getUrlRenderer().renderContextRelativeUrl(shortcut.path()))
                .add(card);
    }

    private Component card(Component... parts) {
        return new SwCard("card").setSize(CardBehavior.Size.SMALL).add(parts);
    }

    private Component icon(Shortcut shortcut) {
        return new SwIcon("icon", shortcut.icon());
    }

    private Component shortcutTitle(Shortcut shortcut) {
        return new Label("title", shortcut.title());
    }

    private Component description(Shortcut shortcut) {
        return new Label("description", shortcut.description());
    }
}
