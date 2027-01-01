# HelpDesk — system brief

> Reconstructed on 2026-12-14 with the `system-brief` skill (airails.dev) from `docs/project.md`, `docs/requirements.md`,
> the README and the slices' specs, and confirmed by the stakeholder. Like every brief it is inception input, not a
> source of truth: once a capability's spec exists in its `package-info.java`, the spec is authoritative and this
> brief is not kept in sync.

## System
- name: `helpdesk`
- mission: let the residents of a gated community report maintenance and service problems as tickets, get each one to a staff member who handles that kind of work, and follow it until it is resolved, while administrators oversee the work and watch how well the community is supported
- vision: no problem in the community goes unnoticed, unowned or forgotten

## Actors
- primary: a resident — reports problems in the community, follows them until they are fixed, and asks about the community
- primary: a staff member — works on the problems of the kinds of work they handle until each is resolved
- primary: an administrator — runs the help desk: the people, the kinds of work, who works on what, and how well it goes
- primary: an AI client — works with tickets on behalf of a signed-in resident, staff member or administrator
- external: a chat model — answers questions from the community's own documents and drafts tickets from a described problem
- external: a mail server — delivers notifications to the people concerned

## Capabilities
1. `residents` — existing — an administrator gives each resident an account and keeps their flat and contact details; the system lets only residents an administrator added sign in as residents. _(first: in `docs/requirements.md`'s dependency order every later capability needs the people who use it; nobody registers themselves)_
2. `categories` — existing — an administrator keeps the kinds of maintenance work the community handles; the system offers only the active ones for new tickets and for staff.
3. `staff` — existing — an administrator keeps the staff members and the kinds of work each one handles; the system knows at all times who may take a ticket of each kind.
4. `tickets` — existing — a resident or an administrator reports a problem, also through an AI client, and a staff member works it through to resolved; the system gets each ticket to someone who handles its kind of work and keeps its whole history, with comments and photos, until it is closed.
5. `notifications` — new — a resident or a staff member learns about every change to a ticket that concerns them without having to look; the system tells the people concerned by email.
6. `analytics` — existing — an administrator sees how the help desk is doing; the system shows how many tickets there are and where, how fast they are resolved, and how much work each staff member has.
7. `assistant` — existing — a signed-in resident, staff member or administrator gets answers from the community's own documents, and a resident or administrator raises a ticket by describing the problem in the conversation; the system answers only from those documents and creates a ticket only when the person confirms it.
8. `residents` — extends — an administrator keeps a resident's details up to date and deactivates a resident; what a deactivated resident may still do is for this extension's brief to settle.

## Interactions
- `staff` relies on `categories` for which kinds of work exist and which are active
- `tickets` relies on `categories` for which kinds of work a new ticket may be filed under
- `tickets` relies on `staff` for who may take a ticket of each kind, and for learning that a staff member was deactivated, so their open tickets are handed over
- `notifications` relies on `tickets` for each change to a ticket and the people it concerns
- `notifications` relies on the mail server for delivering the notifications
- `analytics` relies on `tickets` for the figures about tickets and the work done on them
- `assistant` relies on `categories` for the kinds of work a drafted ticket may be filed under, and on `tickets` for raising a confirmed draft
- `assistant` relies on the chat model for answers and drafts

## Language
- Resident — a person who lives in the community and reports problems; owned by `residents`
- Staff member — a person who works on tickets of the kinds of work they handle; owned by `staff`
- Administrator — a person who runs the help desk; one always exists, and no capability manages administrators
- Category — a kind of maintenance work, such as plumbing or electrical, that tickets are filed under and staff members handle; owned by `categories`
- Ticket — a problem in the community reported to the help desk and followed until it is closed; owned by `tickets`
- Assignee — the staff member a ticket is given to; owned by `tickets`
- Status — how far a ticket has come: open, in progress, resolved, closed; owned by `tickets`
- Deactivated — said of a category, a staff member or, once extended, a resident: kept on record, but offered for nothing new
- Notification — an email telling a person concerned about a change to a ticket; owned by `notifications`

## Invariants
- only an administrator manages residents, staff members and categories, gives a ticket to a staff member, and sees how the help desk is doing
- every account is created by an administrator; nobody registers themselves
- one email address identifies one person, whatever their role
- a new ticket is filed only under an active category
- a deactivated category or staff member stays on record: tickets keep their category, and a resolved ticket keeps the staff member who did the work
- a ticket follows the same rules for the same person whether it is handled in the help desk itself, through the assistant or through an AI client
- nobody learns that a ticket exists unless they may see it

## Success measures
- residents get answers from the assistant instead of raising tickets for questions the community's documents already answer

## Out of scope
- nothing was weighed and excluded at system level; each capability's own exclusions are in its brief

## Decisions
- record: "resident" is the word for a person who lives in the community _(rejected: "user", the name of their role; "customer", from the README banner)_
- record: `residents` and `staff` are two capabilities _(rejected: one `people` capability for everyone who signs in — staff members handle categories, are deactivated and hand over their tickets, residents have a flat)_
- record: `assistant` is one capability: answers and raising a ticket happen in one conversation _(rejected: raising a ticket through the conversation as part of `tickets`)_
- record: `notifications` is a capability of its own _(rejected: telling the people concerned as part of `tickets`; leaving it unnamed behind `tickets`)_
- record: editing and deactivating a resident are in scope, as an extension of `residents` _(rejected: keeping them out of scope)_
- record: the page frame, the welcome for visitors and signing in are the frame around the capabilities, not capabilities _(rejected: briefing them as capabilities of their own)_
- record: nobody registers themselves, because only the administrator knows who lives or works in the community (2027-01-01) _(rejected: self-registration)_

## Open issues
- none
