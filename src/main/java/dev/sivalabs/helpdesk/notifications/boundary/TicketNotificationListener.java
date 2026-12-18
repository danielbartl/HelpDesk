package dev.sivalabs.helpdesk.notifications.boundary;

import dev.sivalabs.helpdesk.notifications.control.NotificationMessagingConfig;
import dev.sivalabs.helpdesk.notifications.control.TicketNotifications;
import dev.sivalabs.helpdesk.tickets.entity.TicketAssignedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketCommentAddedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketCreatedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketStatusChangedEvent;
import dev.sivalabs.helpdesk.tickets.entity.TicketUpdatedEvent;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Takes the ticket events from RabbitMQ (the {@value NotificationMessagingConfig#QUEUE} queue), so emails go out after
 * the change is committed and off the request thread. A failed send is retried; one that keeps failing goes to the
 * dead-letter queue.
 */
@Component
@RabbitListener(queues = NotificationMessagingConfig.QUEUE)
class TicketNotificationListener {
    private final TicketNotifications notifications;

    TicketNotificationListener(TicketNotifications notifications) {
        this.notifications = notifications;
    }

    @RabbitHandler
    public void on(TicketCreatedEvent event) {
        notifications.on(event);
    }

    @RabbitHandler
    public void on(TicketAssignedEvent event) {
        notifications.on(event);
    }

    @RabbitHandler
    public void on(TicketStatusChangedEvent event) {
        notifications.on(event);
    }

    @RabbitHandler
    public void on(TicketUpdatedEvent event) {
        notifications.on(event);
    }

    @RabbitHandler
    public void on(TicketCommentAddedEvent event) {
        notifications.on(event);
    }
}
