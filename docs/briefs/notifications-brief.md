# notifications — capability brief

> Written on 2026-12-14 with the `capability-brief` skill (airails.dev) from the stakeholder's answers, which confirm
> what the help desk already does, except that deactivated people are no longer told. Inception input for
> `/fullstack4j new notifications`: once the spec exists in the slice's `package-info.java`, the spec is authoritative
> and this brief is not kept in sync.

## Story
As a resident or a staff member concerned by a ticket, I want an email whenever someone else changes it so that I learn about the change without having to look.

## Capability
- name: `notifications`
- kind: new
- responsibility: tell the people concerned by email about every change to a ticket that someone else made, and never lose a notification silently
- operations: `notify-ticket-change`
- relies on: capability `tickets` — each change to a ticket, the ticket as it is now, who made the change and who was its assignee before | capability `residents` and capability `staff` — each person's name and email, and whether they are deactivated | external mail server — delivering the emails
- entities: none

## Inputs
- ticket change: the kind of change (created, assigned or handed over, moved to another status, updated, commented on), the ticket as it is now (number, title, status, priority, raiser, assignee), who made the change, and for its kind the comment, the previous status or the previous assignee; required: all but the kind's extra and the assignee; invalid when: never — it comes from capability `tickets`, which announces only stored changes

## Acceptance criteria
### A ticket is created
- Given a resident or an administrator created a ticket
- When `tickets` announces it
- Then the system emails the raiser and the assignee, leaving out whoever created it, with the subject "Ticket #<number> created: <title>"

### A ticket is assigned
- Given an administrator gave a ticket to a staff member
- When `tickets` announces it
- Then the system emails the raiser, the new assignee and the previous assignee, leaving out the administrator, with the subject "Ticket #<number> assigned: <title>" and the previous assignee's name

### A ticket is handed over
- Given a staff member was deactivated and their ticket was handed over
- When `tickets` announces it
- Then the system emails the raiser and the new assignee with the subject "Ticket #<number> assigned: <title>", saying "The previous assignee was deactivated, so the work was handed over."; the previous assignee, being deactivated, is not told

### A ticket moves to another status
- Given the assignee or an administrator moved a ticket
- When `tickets` announces it
- Then the system emails the raiser and the assignee, leaving out whoever moved it, with the subject "Ticket #<number> is now <status>: <title>" and the previous status

### A ticket is updated
- Given an administrator changed a ticket's title, description, priority or category
- When `tickets` announces it
- Then the system emails the raiser and the assignee, leaving out the administrator, with the subject "Ticket #<number> updated: <title>"

### A ticket is commented on
- Given the raiser, the assignee or an administrator commented on a ticket
- When `tickets` announces it
- Then the system emails the raiser and the assignee, leaving out the author, with the subject "New comment on ticket #<number>: <title>" and the comment

### What every email says
- When the system emails about a change
- Then the email says what changed and who changed it, and shows the ticket's number and title, status, priority, raiser and assignee ("Not assigned yet" when it has none), with a link to the ticket

### The administrator gets a copy
- When the system emails about a change
- Then a copy goes to the help desk's administrator address

### Nobody else is concerned
- Given everyone concerned made the change themselves or is deactivated, or the ticket has no assignee and its raiser made the change
- When `tickets` announces it
- Then the system emails the help desk's administrator address alone

### A deactivated person is not told
- Given the raiser or an assignee is deactivated
- When `tickets` announces a change to the ticket
- Then the system leaves them out, as it does the person who made the change

### The mail server is unavailable
- Given the mail server is unavailable
- When the system emails about a change
- Then the change to the ticket stands; the system tries again three times, after 1, 2 and 4 seconds, and sets a notification that still fails aside to be looked at, never losing it silently

### A change is rejected
- When a change to a ticket is rejected or refused, or changes nothing
- Then the system sends nothing, because `tickets` announces nothing

## Lifecycle
- a notification is tried until it is delivered or its retries are used up, then set aside until someone looks at it

## Out of scope
- notifications about anything but a change to a ticket
- the changes themselves and who is concerned by them — `tickets`
- the people, their emails and whether they are deactivated — `residents`, `staff`

## Decisions
- record: `notifications` is a capability of its own that learns of changes from `tickets` _(rejected: `tickets` sending emails itself)_
- record: the person who made a change is never told about it _(rejected: telling everyone concerned)_
- record: the help desk's administrator address gets a copy of every email, and the email alone when nobody else is concerned _(rejected: no copy; a copy only for some changes)_
- record: a deactivated resident or staff member is no longer concerned and gets no email _(rejected: telling them as before)_
- record: a change stands when its email cannot be sent; the email is retried and then set aside _(rejected: undoing the change; dropping the email)_
- record: in rare cases a person may get the same notification twice, when it is tried again after it actually went through _(why: a repeated email does less harm than a lost one; decided on 2027-01-01; rejected: recording which emails were sent to rule out repeats)_
- record: the log names the ticket and how many addresses an email went to, not the addresses (2027-01-01) _(rejected: logging the addresses)_

## Open issues
- none
