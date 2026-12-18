/// What other components call, without transactions or authorization, which the caller's boundary brings:
/// `TicketDesk` to raise a ticket (refused with `InactiveCategoryException`), `TicketStatistics` with the records it
/// returns, and `TicketMessagingConfig`, the RabbitMQ contract of the events. The events and the values they carry
/// (`TicketSnapshot`, `TicketStatus`, `TicketPriority`) live in `entity` and are exposed on their own as the `events`
/// named interface.
@NamedInterface("control")
package dev.sivalabs.helpdesk.tickets.control;

import org.springframework.modulith.NamedInterface;
