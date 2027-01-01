# residents — capability brief

> Reconstructed on 2026-12-14 with the `capability-brief` skill (airails.dev) from the `residents` spec, as if written
> at inception. Inception input, not a source of truth: the spec in the slice's `package-info.java` is authoritative
> and this brief is not kept in sync.

## Capability
- name: `residents`
- kind: new
- goal: an administrator gives each resident of the community an account and keeps their flat and contact details
- responsibility: keep the residents of the community, with their flat number and contact details, and let only the residents an administrator added sign in as residents

## Actors
- primary: an administrator
- supporting: none

## Main scenario
1. `list-residents` — the administrator asks for the residents.
2. `add-resident` — the administrator adds a resident with a name, an email, an initial password, a flat number, a mobile and an optional permanent address.
3. The system stores the resident with their email in lower case and their flat number, mobile and permanent address trimmed, a blank permanent address stored as none, and lets them sign in with their email and initial password.
4. The system returns every resident, active and inactive, with their name, email, flat number and mobile; ordered by name; no limit; staff members and administrators are not listed; when there is none, "No residents yet".

## Inputs
- resident: name, email, initial password, flat number, mobile, permanent address; required: name, email, initial password, flat number, mobile; invalid when: a required part is blank; the email is not a valid email address; the initial password is shorter than 8 characters; the mobile, once trimmed, is not 10 to 15 digits with an optional leading +; the name is longer than 100 characters, the flat number longer than 20 or the permanent address longer than 500; another person already has the email, ignoring case

## Extensions
- 2a. the same resident is added again -> reject it, because another person already has the email
- *a. anyone but an administrator lists or adds residents, or opens their pages -> refuse

## Lifecycle
- none

## Entities
- Resident

## Out of scope
- editing or deactivating a resident — a later extension of `residents`
- signing in and the account itself — the frame around the capabilities
- a resident's tickets — `tickets`

## Decisions
- record: an email belongs to one person, whatever their role, ignoring case _(rejected: unique per role)_ — the email signs the person in
- record: an administrator adds every resident _(rejected: residents registering themselves)_
- record: an initial password longer than BCrypt takes, 72 bytes, is rejected (2027-01-01) _(rejected: a server error, as before)_

## Open issues
- none
