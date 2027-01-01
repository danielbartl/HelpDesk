/// # Notifications
/// > Emails the people concerned when a ticket changes.
///
/// `notifications` takes the tickets' events from RabbitMQ in its boundary and sends one HTML email per event from
/// its control (`TicketNotifications`): to the resident who raised the ticket and its assignee, never to the user who
/// made the change or to a deactivated user, with a copy to the help desk administrator. An event that
/// `tickets` sends twice, which is rare, is emailed twice.
@ApplicationModule(displayName = "Notifications")
package dev.sivalabs.helpdesk.notifications;

import org.springframework.modulith.ApplicationModule;
