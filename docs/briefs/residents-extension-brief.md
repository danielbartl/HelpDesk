# residents (extension) — capability brief

> Written on 2026-12-14 with the `capability-brief` skill (airails.dev) from the stakeholder's answers. Inception input
> for `/fullstack4j new residents`, which extends the existing spec with new requirement ids: once the spec says it,
> the spec is authoritative and this brief is not kept in sync.

## Story
As an administrator, I want to correct a resident's details, deactivate a resident who no longer lives in the community and activate them again so that the list of residents stays current and only current residents sign in.

## Capability
- name: `residents`
- kind: extends `residents`
- operations: `update-resident`, `deactivate-resident`, `activate-resident`
- relies on: none
- entities: none

## Inputs
- resident's details: name, email, flat number, mobile, permanent address; required: name, email, flat number, mobile; invalid when: a required part is blank; the email is not a valid email address; the mobile, once trimmed, is not 10 to 15 digits with an optional leading +; the name is longer than 100 characters, the flat number longer than 20 or the permanent address longer than 500; another person already has the email, ignoring case

## Acceptance criteria
### A resident's details are corrected
- Given a resident
- When the administrator updates their name, email, flat number, mobile and permanent address
- Then the system stores them with the email in lower case and the flat number, mobile and permanent address trimmed, a blank permanent address stored as none, and lists the resident with the new details; the password stays as it was

### The resident keeps their own email
- Given a resident
- When the administrator updates them with their own email in another case
- Then the system accepts the update

### An inactive resident is corrected
- Given a deactivated resident
- When the administrator updates their details
- Then the system stores them under the same rules, and the resident stays inactive

### The resident does not exist
- When the administrator updates, deactivates or activates someone who is not a resident
- Then the system reports that the resident was not found and changes nothing

### A resident is deactivated
- Given an active resident
- When the administrator deactivates them
- Then the system lists them as inactive and refuses them sign-in, signs them out at once if they are signed in, and refuses them through the assistant and through an AI client too; their tickets stay as they are and are still worked on

### A resident is deactivated again
- Given a deactivated resident
- When the administrator deactivates them again
- Then the system changes nothing

### A resident is activated
- Given a deactivated resident
- When the administrator activates them
- Then the system lists them as active and lets them sign in again with their email and password

### Only an administrator
- When anyone but an administrator updates, deactivates or activates a resident
- Then the system refuses

## Lifecycle
- a resident is active from being added until they are deactivated, and again once they are activated; only an active resident signs in

## Out of scope
- changing or resetting a resident's password
- what happens to a deactivated resident's tickets — they stay as they are, in `tickets`
- whether a deactivated resident gets emails — `notifications` leaves them out

## Decisions
- record: an administrator corrects every detail but the password _(rejected: also setting a new password)_
- record: a deactivated resident cannot sign in, but their tickets stay as they are and are still worked on _(rejected: closing their open tickets; letting them sign in to follow their tickets)_
- record: deactivating and activating behave as they do for staff: a repeat changes nothing, and an inactive resident can still be edited _(rejected: rejecting a repeat; editing only active residents)_
- record: a resident who is signed in when they are deactivated is signed out at once; the same holds for staff (2027-01-01) _(rejected: refusing them only at their next sign-in)_
