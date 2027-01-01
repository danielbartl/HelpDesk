/// # Tickets
/// > Let residents report problems in the community as tickets, get each one to a staff member who handles its
/// > category, and follow it through to closed, with comments and photos along the way.
///
/// ## Operations
/// - `create-ticket`: raise a ticket, with up to 3 images, and assign it automatically (`Tickets.createTicket`;
///   `Tickets.createTicket` for other components)
/// - `list-my-tickets`: the tickets a resident raised, by status (`Tickets.findTickets`,
///   `Tickets.countByStatus`)
/// - `list-assigned-tickets`: the tickets assigned to a staff member, by status (`Tickets.findTickets`,
///   `Tickets.countByStatus`)
/// - `list-all-tickets`: every ticket, filtered by status, priority, category and assignee
///   (`Tickets.findAllTickets`)
/// - `view-ticket`: one ticket with its comments and images (`Tickets.getTicket`, `findComments`,
///   `findAttachments`, `getAttachment`)
/// - `change-ticket-status`: move a ticket along its workflow (`Tickets.changeStatus`)
/// - `assign-ticket`: give a ticket to a staff member by hand (`Tickets.assignTicket`)
/// - `update-ticket`: change a ticket's title, description, priority and category (`Tickets.updateTicket`)
/// - `comment-on-ticket`: add a comment to a ticket (`Tickets.addComment`)
/// - `hand-over-tickets`: give a deactivated staff member's open work to others
///   (`TicketDesk.onStaffDeactivated`)
/// - `offer-ticket-tools`: the ticket operations as MCP tools for AI clients (`TicketMcpTools`)
/// - `report-ticket-analytics`: counts, flows, resolution times and staff performance for the analytics page
///   (`TicketStatistics`); its requirements are stated in the analytics component's spec, R1 to R5
///
/// ## Requirements
/// ### R1: Create a ticket
/// - R1.1 — When a resident or an ADMIN creates a ticket, the component shall store it as OPEN, raised by them, with
/// its
///   title and description trimmed.
/// - R1.2 — When a ticket is created, the component shall assign it to the active staff member who handles its category
///   and has the fewest OPEN and IN_PROGRESS tickets, and on a tie to the one with the lowest id.
/// - R1.3 — When a ticket is created in a category that no active staff member handles, the component shall leave it
///   unassigned for an ADMIN to assign.
/// - R1.4 — If the title or the description is blank, or the priority or the category is missing, then the component
///   shall reject the ticket.
/// - R1.5 — If the title is longer than 200 characters or the description longer than 5000, then the component shall
///   reject the ticket.
/// - R1.6 — If the category is unknown or inactive, then the component shall reject the ticket.
/// - R1.7 — If a staff member creates a ticket, then the component shall refuse.
/// - R1.8 — While a ticket is being created, the New Ticket page shall ignore further clicks on Create Ticket, so that
/// a
///   double click makes one ticket.
///
/// ### R2: Images
/// - R2.1 — When a ticket is created with images, the component shall store each with its file name and the type
/// detected
///   from its content, and list them with the ticket.
/// - R2.2 — When an image is stored, the component shall keep only the last part of its file name, without control
///   characters or quotes, and at most 200 characters long. _(why: the name goes into a download header)_
/// - R2.3 — If more than 3 images are attached, then the component shall reject the ticket.
/// - R2.4 — If an image is larger than 5 MB, then the component shall reject the ticket.
/// - R2.5 — If a file's content is not a PNG, JPEG, GIF or WebP image, then the component shall reject the ticket,
///   whatever its name says.
/// - R2.6 — If someone who may not view the ticket asks for one of its images, then the component shall report that it
///   was not found.
///
/// ### R3: Lists
/// - R3.1 — The component shall list a resident the tickets they raised, and only those.
/// - R3.2 — The component shall list a staff member the tickets assigned to them, and only those.
/// - R3.3 — The component shall list an ADMIN every ticket.
/// - R3.4 — The component shall list tickets newest first, or by number, title, creation or last update when asked, 20
///   to a page; a column it can't sort by is ignored.
/// - R3.5 — The component shall list each ticket with the names of its category, its raiser and its assignee, a
///   deactivated category labelled "(inactive)".
/// - R3.6 — When a resident or a staff member chooses a status, the component shall list only their tickets in that
///   status, and count their tickets in every status, zero included.
/// - R3.7 — When an ADMIN filters by status, priority, category or assignee, or by tickets with no assignee, the
///   component shall list only the tickets that match every filter chosen.
/// - R3.8 — If a status or filter value is unknown, then the component shall ignore it.
/// - R3.9 — If anyone but a resident opens My Tickets, a staff member Assigned to Me, or an ADMIN All Tickets, then
///   the component shall refuse access.
///
/// ### R4: View a ticket
/// - R4.1 — The component shall show a ticket, with the names of its category, raiser and assignee, to the resident who
///   raised it, the staff member assigned to it and every ADMIN.
/// - R4.2 — If anyone else asks for a ticket, then the component shall report that it was not found.
///   _(why: a ticket's existence must not leak)_
/// - R4.3 — If the ticket does not exist, then the component shall report that it was not found.
///
/// ### R5: Status workflow
/// - R5.1 — When the staff member assigned to a ticket or an ADMIN moves it to a next status, the component shall store
///   it. The next statuses are: OPEN to IN_PROGRESS; IN_PROGRESS to RESOLVED or back to OPEN; RESOLVED to CLOSED or
///   back to IN_PROGRESS.
/// - R5.2 — When a ticket is resolved, the component shall record when; when it is closed, the component shall record
/// when.
/// - R5.3 — When a ticket moves back from RESOLVED or to OPEN, the component shall clear when it was resolved.
/// - R5.4 — If the move is not to a next status, then the component shall reject it. A CLOSED ticket has none.
/// - R5.5 — If the ticket is no longer in the status the user saw, then the component shall reject the move.
///   _(why: someone else changed it meanwhile)_
/// - R5.6 — If the resident who raised a ticket moves it, then the component shall refuse; if anyone who may not view
/// it
///   does, the component shall report that it was not found.
///
/// ### R6: Assign a ticket
/// - R6.1 — When an ADMIN assigns a ticket to an active staff member, the component shall store the assignee, whether
///   or not they handle the ticket's category.
/// - R6.2 — When a ticket is assigned to the staff member it already has, the component shall change nothing.
/// - R6.3 — If the assignee is not an active staff member, then the component shall reject the assignment.
/// - R6.4 — If the ticket is CLOSED, then the component shall reject the assignment.
/// - R6.5 — If anyone but an ADMIN assigns a ticket, then the component shall refuse.
/// - R6.6 — If the ticket does not exist, then the component shall report that it was not found.
///
/// ### R7: Update a ticket
/// - R7.1 — When an ADMIN updates a ticket, the component shall store its title and description trimmed, its priority
/// and
///   its category, and keep its status and assignee.
/// - R7.2 — When a ticket in a category deactivated since is updated, the component shall let it keep that category.
/// - R7.3 — If an update moves the ticket to an unknown or inactive category, then the component shall reject it.
/// - R7.4 — If the title, description, priority or category breaks a rule of R1.4 or R1.5, then the component shall
///   reject the update.
/// - R7.5 — If anyone but an ADMIN updates a ticket, then the component shall refuse.
/// - R7.6 — If the ticket does not exist, then the component shall report that it was not found.
/// - R7.7 — When an update leaves the details as they are, apart from surrounding whitespace and line endings, the
///   component shall change nothing.
///
/// ### R8: Comments
/// - R8.1 — When the resident who raised a ticket, the staff member assigned to it or an ADMIN comments on it, the
///   component shall add the comment trimmed and list the ticket's comments oldest first, with their authors' names and
///   those by the raiser marked.
/// - R8.2 — If the comment is blank or longer than 2000 characters, then the component shall reject it.
/// - R8.3 — If the ticket is CLOSED, then the component shall reject the comment.
/// - R8.4 — If anyone else comments on a ticket or asks for its comments, then the component shall report that it was
/// not
///   found.
///
/// ### R9: Hand over a deactivated staff member's tickets
/// - R9.1 — When a staff member is deactivated, the component shall give each of their OPEN and IN_PROGRESS tickets to
///   another active staff member who handles its category, chosen as in R1.2, counting the tickets handed over
///   before it.
/// - R9.2 — When no other active staff member handles a ticket's category, the component shall leave the ticket
///   unassigned.
/// - R9.3 — When a staff member is deactivated, the component shall leave their RESOLVED and CLOSED tickets assigned to
///   them. _(why: a record of who did the work)_
///
/// ### R10: Events
/// - R10.1 — When a ticket is created, assigned or handed over, moved to another status, updated or commented on,
///   the component shall publish the matching `TicketEvent`, with the ticket as it is now and who did it.
/// - R10.2 — When a ticket's change commits, the component shall send its event to the `helpdesk.tickets` exchange with
///   the routing key `ticket.created`, `ticket.assigned`, `ticket.status-changed`, `ticket.updated` or
///   `ticket.comment-added`.
/// - R10.3 — If a change is rejected or refused, or changes nothing, then the component shall publish nothing.
/// - R10.4 — If an event cannot be sent when its change commits, then the component shall keep the change and send the
///   event again every minute until RabbitMQ takes it, also after a restart. _(why: nobody misses a change; an event
///   that arrives twice in rare cases does less harm than one that never arrives)_
/// - R10.5 — When an event was sent, the component shall delete it from the table that keeps the events to send. _(why:
///   it holds what people wrote, such as comments)_
///
/// ### R11: Tools for AI clients
/// - R11.1 — The component shall offer MCP tools to list categories and tickets, get a ticket, create a ticket,
/// comment,
///   change a ticket's status and assign a ticket.
/// - R11.2 — If an MCP client does not sign in, then the component shall refuse it.
/// - R11.3 — The component shall run each tool as the signed-in user, under the rules of R1 to R8.
///
/// ## Events
/// - publishes `TicketCreatedEvent`, `TicketAssignedEvent`, `TicketStatusChangedEvent`, `TicketUpdatedEvent` and
///   `TicketCommentAddedEvent` (R10.1), each sent to RabbitMQ after its transaction commits (R10.2, R10.4)
/// - listens to `StaffDeactivatedEvent` from `staff`, within the deactivating transaction (R9)
///
/// ## Calls
/// - `CategoryCatalog` (control) from `categories`: category names and which are active (R1.6, R3.5, R7.3)
/// - `StaffDirectory` from `staff`: who handles a category and who is active staff (R1.2, R6.3, R9.1)
/// - `UserAccounts` from `users`: the names of raisers, assignees and comment authors (R3.5, R4.1, R8.1)
/// - `AccessPolicy` from `users`: who may view, change, assign and comment (R3.9, R4, R5.6, R6.5, R7.5, R8.4)
///
/// ## Entities
/// - `TicketEntity`: a ticket: title, description, priority, status, category, raiser, assignee, and when it was
///   created, updated, resolved and closed
/// - `CommentEntity`: a comment on a ticket, by its author
/// - `TicketAttachmentEntity`: an image attached to a ticket, with its file name, type and bytes
///
/// ## Out of scope
/// - emailing people about ticket events (`notifications`, which listens on RabbitMQ)
/// - the categories and the staff themselves (`categories`, `staff`)
/// - the analytics page (`analytics`)
@ApplicationModule(displayName = "Tickets")
package dev.sivalabs.helpdesk.tickets;

import org.springframework.modulith.ApplicationModule;
