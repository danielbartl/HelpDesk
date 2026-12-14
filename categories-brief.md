# categories — capability brief

> Reconstructed on 2026-12-14 with the `capability-brief` skill (airails.dev) from the `categories` spec, as if written
> at inception. Inception input, not a source of truth: the spec in the slice's `package-info.java` is authoritative
> and this brief is not kept in sync.

## Capability
- name: `categories`
- kind: new
- goal: an administrator keeps the kinds of maintenance work the community handles
- responsibility: keep the categories that tickets are filed under and staff members handle, and offer only the active ones for new work

## Actors
- primary: an administrator
- supporting: none

## Main scenario
1. `list-categories` — the administrator asks for the categories.
2. `add-category` — the administrator adds a category with a name and an optional description.
3. The system stores it as active, with its name trimmed and a blank description stored as none.
4. `update-category` — the administrator renames a category or changes its description.
5. `deactivate-category` — the administrator deactivates a category; the system no longer offers it for new tickets or staff, but still lists it, and tickets keep it.
6. `activate-category` — the administrator activates a deactivated category; the system offers it again.
7. The system returns every category, active and inactive, with its name, description and whether it is active; ordered by name; no limit; when there is none, "No categories yet".

## Inputs
- category: name, description; required: name; invalid when: the name is blank or longer than 100 characters, the description is longer than 500 characters, or another category has the same name, ignoring case

## Extensions
- 4a. the category does not exist -> report it as not found
- 4b. the category keeps its own name in another case -> accept the update
- *a. anyone but an administrator manages categories or opens their pages -> refuse
- *b. (optional) capability `staff`, `tickets` or `assistant` asks which categories are offered -> `offer-categories`: return the active categories, ordered by name, and tell whether a given category exists and is active

## Lifecycle
- a category is active from being added until it is deactivated, and again once it is activated

## Entities
- Category

## Out of scope
- deleting a category — tickets keep the category they were filed under
- which staff members handle a category — `staff`
- the tickets filed under a category — `tickets`

## Decisions
- record: a category is deactivated, never deleted _(rejected: deleting a category)_
- record: category names are unique ignoring case _(rejected: names that differ only in case)_
- record: only an active category is offered for new tickets _(rejected: offering every category)_

## Open issues
- deactivating or activating a category that does not exist: the spec does not say (the code reports it as not found)
- deactivating an inactive category or activating an active one: the spec does not say (the code changes nothing)
