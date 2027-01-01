package dev.sivalabs.helpdesk.tickets.boundary;

import dev.sivalabs.helpdesk.tickets.control.TicketMessagingConfig;
import dev.sivalabs.helpdesk.tickets.entity.TicketEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the {@link TicketEvent}s the component publishes to the {@value TicketMessagingConfig#EXCHANGE} topic exchange,
 * routed by {@link TicketMessagingConfig#routingKey}, once the change's transaction commits: a change that rolls back
 * announces nothing.
 *
 * <p>An event that cannot be sent (the broker is down) doesn't undo the change. Spring Modulith's event publication
 * registry stores each event with the change and marks it failed when {@link #send} throws, or when a crash kept it
 * from being sent ({@code spring.modulith.events.staleness}); {@link #resendFailed} sends those again. An event may
 * thus arrive twice, when the broker took it but its confirmation got lost.
 */
@Component
class TicketEventRelay {
    private static final Logger LOG = LoggerFactory.getLogger(TicketEventRelay.class);

    private static final long CONFIRMATION_TIMEOUT_MILLIS = 5_000;

    private final RabbitTemplate rabbitTemplate;
    private final FailedEventPublications failedPublications;

    TicketEventRelay(RabbitTemplate rabbitTemplate, FailedEventPublications failedPublications) {
        this.rabbitTemplate = rabbitTemplate;
        this.failedPublications = failedPublications;
    }

    @TransactionalEventListener(fallbackExecution = true)
    void send(TicketEvent event) {
        var routingKey = TicketMessagingConfig.routingKey(event);
        try {
            rabbitTemplate.invoke(rabbit -> {
                rabbit.convertAndSend(TicketMessagingConfig.EXCHANGE, routingKey, event);
                // without the broker's confirmation, a message lost on the way would count as sent
                rabbit.waitForConfirmsOrDie(CONFIRMATION_TIMEOUT_MILLIS);
                return null;
            });
            LOG.debug("Published {} for ticket #{}", routingKey, event.ticket().id());
        } catch (AmqpException e) {
            LOG.warn(
                    "Could not publish {} for ticket #{}, will try again: {}",
                    routingKey,
                    event.ticket().id(),
                    e.getMessage());
            throw e;
        }
    }

    @Scheduled(fixedDelayString = "${helpdesk.tickets.resend-interval}")
    void resendFailed() {
        failedPublications.resubmit(ResubmissionOptions.defaults()
                .withFilter(publication -> publication.getEvent() instanceof TicketEvent));
    }
}
