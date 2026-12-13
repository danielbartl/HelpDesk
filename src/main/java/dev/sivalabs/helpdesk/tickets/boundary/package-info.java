/// What other slices may use: `TicketAPI` to raise a ticket (refused with `InactiveCategoryException`),
/// `TicketAnalyticsAPI` with the records it returns,
/// `TicketMessagingConfig` (the RabbitMQ contract of the slice's events), and the ticket pages. The events and the
/// values they carry (`TicketSnapshot`, `TicketStatus`, `TicketPriority`) live in `entity` and are exposed on their own
/// as the `events` named interface.
@NamedInterface("boundary")
package dev.sivalabs.helpdesk.tickets.boundary;

import org.springframework.modulith.NamedInterface;
