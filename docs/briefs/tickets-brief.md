# tickets — capability brief

> Reconstructed on 2026-12-14 with the `capability-brief` skill (airails.dev) from the `tickets` spec, as if written at
> inception. Inception input, not a source of truth: the spec in the slice's `package-info.java` is authoritative and
> this brief is not kept in sync.

## Capability
- name: `tickets`
- kind: new
- goal: a resident gets a problem in the community to someone who handles that kind of work, and follows it until it is closed
- responsibility: take each reported problem as a ticket, give it to an active staff member who handles its category, and keep its whole history, with comments and photos, from open to closed

## Actors
- primary: a resident — reports problems and follows them
- primary: a staff member — works the tickets assigned to them
- primary: an administrator — reports problems too, oversees every ticket, assigns and corrects tickets
- primary: an AI client — does the same on behalf of a signed-in resident, staff member or administrator
- supporting: categories — capability `categories`; which categories exist, their names and which are active
- supporting: staff — capability `staff`; who handles a category, who is an active staff member, and that a staff member was deactivated

## Main scenario
1. `create-ticket` — a resident or an administrator reports a problem with a title, a description, a priority, a category and up to 3 images.
2. The system stores the ticket as open, raised by them, with its title and description trimmed and each image with its file name and the type its content shows. It assigns the ticket to the active staff member who handles its category and has the fewest open and in-progress tickets; on a tie, the one added first.
3. `list-my-tickets` — the resident asks for the tickets they raised, optionally in one status; `list-assigned-tickets` — the staff member asks for the tickets assigned to them, optionally in one status; `list-all-tickets` — the administrator asks for every ticket, optionally filtered by status, priority, category and assignee, or to tickets with no assignee.
4. `view-ticket` — the raiser, the assignee or an administrator opens a ticket and sees it with its category, raiser and assignee, its images and its comments, oldest first, with their authors and those by the raiser marked.
5. `change-ticket-status` — the assignee or an administrator moves the ticket to a next status: open to in progress; in progress to resolved or back to open; resolved to closed or back to in progress. The system records when the ticket was resolved and when it was closed, and forgets when it was resolved when it moves back from resolved or to open.
6. `comment-on-ticket` — the raiser, the assignee or an administrator comments on the ticket; the system stores the comment trimmed.
7. The system announces each stored change — created, assigned or handed over, moved to another status, updated, commented on — with the ticket as it is now and who made the change.
8. The system returns a list of tickets, each with its number, title, status, priority, category, raiser and assignee by name and a deactivated category labelled "(inactive)"; newest first, or by number, title, creation or last update when asked; 20 to a page; with the person's count of tickets in every status, zero included; when there is none, "No tickets yet" (a resident, an administrator) or "No tickets assigned to you" (a staff member), and when a status or filter matches none, "No tickets with this status." or "No tickets match these filters.".

## Inputs
- ticket: title, description, priority (low, medium, high, critical), category, images; required: title, description, priority, category; invalid when: the title or description is blank; the title is longer than 200 characters or the description longer than 5000; the category is unknown or inactive; more than 3 images; an image larger than 5 MB; an image whose content is not PNG, JPEG, GIF or WebP, whatever its name says
- image name: kept as its last part only, without control characters or quotes, at most 200 characters — it is offered again when the image is downloaded
- status move: the next status and the status the person saw; required: both; invalid when: the next status does not follow the current one
- comment: text; required; invalid when: blank or longer than 2000 characters
- list request: status, sort column, page, and for an administrator the filters; required: none

## Extensions
- 1a. a staff member creates a ticket -> refuse
- 2a. no active staff member handles the category -> leave the ticket unassigned for an administrator to assign
- 3a. a status, filter value or sort column is unknown -> ignore it
- 3b. anyone but a resident opens their own tickets, a staff member those assigned to them, or an administrator every ticket -> refuse access
- 4a. the ticket does not exist -> report it as not found
- 4b. anyone who may not view the ticket asks for it, its images or its comments, or tries to change it -> report it as not found, so that a ticket's existence does not leak
- 5a. the raiser moves their own ticket -> refuse
- 5b. the ticket is no longer in the status the person saw -> reject the move, because someone else changed it meanwhile
- 5c. the ticket is closed -> reject the move; a closed ticket has no next status
- 6a. the ticket is closed -> reject the comment
- 7a. a change is rejected or refused, or changes nothing -> announce nothing
- *a. (optional) `assign-ticket` — an administrator gives the ticket to an active staff member, whether or not they handle its category -> store the assignee; the same assignee again changes nothing; reject an assignee who is not an active staff member and a closed ticket; refuse anyone but an administrator
- *b. (optional) `update-ticket` — an administrator changes the title, description, priority and category -> store them under the rules of a new ticket, keep the status and the assignee; a category deactivated since may be kept, a move to an unknown or inactive category is rejected; refuse anyone but an administrator
- *c. capability `staff` reports a staff member deactivated -> `hand-over-tickets`: give each of their open and in-progress tickets to another active staff member who handles its category, chosen as in step 2, counting the tickets handed over before it; leave a ticket unassigned when nobody else handles its category; leave their resolved and closed tickets with them, as a record of who did the work
- *d. (optional) an AI client acts for a signed-in person -> `offer-ticket-tools`: list categories and tickets, get a ticket, create one, comment, change a status and assign, as that person and under the same rules; refuse a client that has not signed in
- *e. (optional) capability `analytics` asks for the figures -> `report-ticket-analytics`, as the `analytics` brief states them

## Lifecycle
- a ticket is open from creation, then in progress, resolved and closed, moving only to a next status; it is kept, closed or not

## Entities
- Ticket, Comment, Image

## Out of scope
- emailing people about changes to tickets — `notifications`
- the categories and the staff themselves — `categories`, `staff`
- the analytics dashboard — `analytics`

## Decisions
- record: a new ticket goes to the least busy active staff member who handles its category _(rejected: an administrator assigns every ticket by hand; rotating through the staff)_
- record: a ticket nobody may see is reported as not found _(rejected: refusing access, which tells that it exists)_
- record: a move is checked against the status the person saw _(rejected: the last move wins)_
- record: resolved and closed tickets stay with a deactivated staff member _(rejected: handing them over too)_
- record: images are checked by their content, not by their name _(rejected: trusting the file name)_
- record: a ticket submitted twice, for example by a double click, makes one ticket (2027-01-01; not built yet, see the [roadmap](../roadmap.md)) _(rejected: two tickets)_
- record: an event is deleted once it was sent, because it holds what people wrote (2027-01-01) _(rejected: keeping every event)_

## Open issues
- none
