# staff — capability brief

> Reconstructed on 2026-12-14 with the `capability-brief` skill (airails.dev) from the `staff` spec, as if written at
> inception. Inception input, not a source of truth: the spec in the slice's `package-info.java` is authoritative and
> this brief is not kept in sync.

## Capability
- name: `staff`
- kind: new
- goal: an administrator keeps the staff members and the kinds of work each one handles
- responsibility: keep the staff members who work on tickets, with their contact details and the categories they handle, and know at all times who may take a ticket of each category

## Actors
- primary: an administrator
- supporting: categories — capability `categories`; which categories exist, their names and which are active

## Main scenario
1. `list-staff` — the administrator asks for the staff members.
2. `add-staff-member` — the administrator adds a staff member with a name, an email, an initial password, a mobile and an optional permanent address.
3. The system stores the staff member handling no category, with their email in lower case and their mobile and permanent address trimmed, a blank permanent address stored as none, and lets them sign in with their email and initial password.
4. `update-staff-member` — the administrator changes a staff member's name, email, mobile, permanent address and categories; no category at all is allowed.
5. `deactivate-staff-member` — the administrator deactivates a staff member; the system lists them as inactive, refuses them sign-in and lets capability `tickets` know, so that their open tickets are handed over.
6. `activate-staff-member` — the administrator activates a deactivated staff member; the system lists them as active and lets them sign in again.
7. The system returns every staff member, active and inactive, with their name, email, mobile and the categories they handle; ordered by name; no limit; residents and administrators are not listed; when there is none, "No staff yet".

## Inputs
- new staff member: name, email, initial password, mobile, permanent address; required: name, email, initial password, mobile; invalid when: a required part is blank; the email is not a valid email address; the initial password is shorter than 8 characters; the mobile, once trimmed, is not 10 to 15 digits with an optional leading +; the name is longer than 100 characters or the permanent address longer than 500; another person already has the email, ignoring case
- staff member's details: name, email, mobile, permanent address, categories; required: name, email, mobile; invalid when: a part breaks a rule of the new staff member; another person already has the email, ignoring case; a category the staff member does not handle yet is inactive

## Extensions
- 4a. the staff member does not exist -> report that the staff member was not found
- 4b. the staff member keeps a category that was deactivated since -> keep it, so that saving other changes does not drop it silently
- 5a. an inactive staff member is deactivated again -> change nothing; their tickets are not handed over again
- *a. anyone but an administrator adds, updates, deactivates or activates a staff member, or opens their pages -> refuse
- *b. (optional) capability `tickets` asks who may take a ticket -> `offer-staff`: return the active staff members who handle a category, in the order they were added, and tell whether a person is an active staff member

## Lifecycle
- a staff member is active from being added until they are deactivated, and again once they are activated; only an active staff member signs in and takes tickets

## Entities
- Staff member, with the categories they handle

## Out of scope
- handing over a deactivated staff member's tickets — `tickets`
- signing in and the account itself — the frame around the capabilities
- the categories themselves — `categories`

## Decisions
- record: a staff member starts with no category; the administrator gives them categories by updating them _(rejected: choosing categories when adding)_
- record: a new category must be active, a category deactivated since may be kept _(rejected: rejecting every inactive category; dropping inactive categories on save)_
- record: deactivating a staff member hands over their open tickets _(rejected: leaving them assigned to someone who cannot sign in)_
- record: a staff member who is signed in when they are deactivated is signed out at once (2027-01-01) _(rejected: refusing them only at their next sign-in)_
- record: deactivating or activating a staff member who does not exist reports that they were not found (2027-01-01) _(rejected: ignoring it)_
- record: an initial password longer than BCrypt takes, 72 bytes, is rejected (2027-01-01) _(rejected: a server error, as before)_

## Open issues
- none
