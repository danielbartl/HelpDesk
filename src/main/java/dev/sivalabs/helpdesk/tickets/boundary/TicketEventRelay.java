package dev.sivalabs.helpdesk.tickets.boundary;

import dev.sivalabs.helpdesk.tickets.control.TicketMessagingConfig;
import dev.sivalabs.helpdesk.tickets.entity.TicketEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the {@link TicketEvent}s the component publishes to the {@value TicketMessagingConfig#EXCHANGE} topic exchange,
 * routed by {@link TicketMessagingConfig#routingKey}, once the change's transaction commits: a change that rolls back
 * announces nothing.
 *
 * <p>A message that cannot be sent (the broker is down) is logged and dropped: the change itself stands. Making
 * delivery guaranteed would need an outbox table.
 */
@Component
class TicketEventRelay {
    private static final Logger LOG = LoggerFactory.getLogger(TicketEventRelay.class);

    private final RabbitTemplate rabbitTemplate;

    TicketEventRelay(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(fallbackExecution = true)
    void send(TicketEvent event) {
        var routingKey = TicketMessagingConfig.routingKey(event);
        try {
            rabbitTemplate.convertAndSend(TicketMessagingConfig.EXCHANGE, routingKey, event);
            LOG.debug("Published {} for ticket #{}", routingKey, event.ticket().id());
        } catch (AmqpException e) {
            LOG.error(
                    "Could not publish {} for ticket #{}",
                    routingKey,
                    event.ticket().id(),
                    e);
        }
    }
}
