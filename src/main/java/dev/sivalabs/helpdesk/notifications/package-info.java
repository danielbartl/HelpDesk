/// # Notifications
/// > Tell the people concerned by email about every change to a ticket that someone else made, and never lose a
/// > notification silently.
///
/// ## Operations
/// - `notify-ticket-change`: email the people concerned by a ticket's change (`TicketNotifications.on`, one per event,
///   called by `TicketNotificationListener`)
///
/// ## Requirements
/// ### R1: Who is told
/// - R1.1 — When a ticket changes, the component shall email the person who raised it and its assignee.
/// - R1.2 — When a ticket is given to another staff member, the component shall email its previous assignee too.
/// - R1.3 — The component shall not email the person who made the change about it.
/// - R1.4 — While a person is deactivated, the component shall not email them.
/// - R1.5 — The component shall send a copy of every email to the help desk's administrator address.
/// - R1.6 — If nobody else is to be told, then the component shall email the administrator address alone.
///
/// ### R2: What the email says
/// - R2.1 — When a ticket is created, the component shall send "Ticket #<number> created: <title>", saying who raised
/// it.
/// - R2.2 — When a ticket is created without an assignee, the component shall say that an administrator will assign it.
/// - R2.3 — When an administrator assigns a ticket, the component shall send "Ticket #<number> assigned: <title>",
///   naming the new and the previous assignee and who assigned it.
/// - R2.4 — When a deactivated staff member's ticket is handed over, the component shall send "Ticket #<number>
///   assigned: <title>", saying that the previous assignee was deactivated.
/// - R2.5 — When a ticket moves to another status, the component shall send "Ticket #<number> is now <status>:
///   <title>", naming the previous status and who moved it.
/// - R2.6 — When a ticket's details are updated, the component shall send "Ticket #<number> updated: <title>", naming
///   who updated them.
/// - R2.7 — When a ticket is commented on, the component shall send "New comment on ticket #<number>: <title>", with
/// the
///   comment and its author.
/// - R2.8 — The component shall show in every email the ticket's number, title, status, priority, raiser and assignee,
///   "Not assigned yet" when it has none, with a link to the ticket.
///
/// ### R3: When an email can't be sent
/// - R3.1 — If an email cannot be sent, then the component shall try again three times, after 1, 2 and 4 seconds.
/// - R3.2 — If the last try fails too, then the component shall set the ticket's event aside in the queue
///   `helpdesk.notifications.ticket-events.dlq`. _(why: someone can look at it; nothing is lost silently)_
///
/// ### R4: What the log says
/// - R4.1 — When an email is sent, the component shall log the ticket, what happened to it and how many addresses the
///   email went to, but not the addresses. _(why: the log is no place for personal data)_
///
/// ## Events
/// - publishes nothing
/// - listens to `TicketCreatedEvent`, `TicketAssignedEvent`, `TicketStatusChangedEvent`, `TicketUpdatedEvent` and
///   `TicketCommentAddedEvent` from `tickets`, which arrive through RabbitMQ (R1, R2)
///
/// ## Calls
/// - `UserAccounts` from `users`: names, email addresses and who is deactivated (R1, R2)
///
/// ## Entities
/// - none: the component keeps nothing; what is still to be sent waits in RabbitMQ
///
/// ## Out of scope
/// - the changes themselves, who is concerned by a ticket, and getting each event to RabbitMQ (`tickets`)
/// - the people, their email addresses and whether they are deactivated (`residents`, `staff`, `users`)
/// - notifications about anything but a change to a ticket
///
/// ## Decisions
/// - D1 — an event that arrives twice, which is rare, is emailed twice (not a record of every email sent, because a
///   repeated email does less harm than a lost one)
/// - D2 — the component learns of changes from events (not `tickets` sending the emails, because a change stands when
///   its email can't be sent)
@ApplicationModule(displayName = "Notifications")
package dev.sivalabs.helpdesk.notifications;

import org.springframework.modulith.ApplicationModule;
