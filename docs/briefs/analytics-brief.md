# analytics — capability brief

> Reconstructed on 2026-12-14 with the `capability-brief` skill (airails.dev) from the `analytics` spec, as if written
> at inception. Inception input, not a source of truth: the spec in the slice's `package-info.java` is authoritative
> and this brief is not kept in sync.

## Capability
- name: `analytics`
- kind: new
- goal: an administrator sees how the help desk is doing
- responsibility: show how many tickets there are and where, how fast they are resolved, and how much work each staff member has, over a recent period

## Actors
- primary: an administrator
- supporting: tickets — capability `tickets`; the figures about the tickets and the work done on them, which it computes because it owns the tickets

## Main scenario
1. `view-analytics` — the administrator asks for the dashboard of the last 7, 30 or 90 days up to today.
2. The system counts every ticket by status in workflow order and by priority in severity order, zero included; by active category, zero included, most first, then by name, and a deactivated category only when it has tickets, labelled "(inactive)"; and shows the number of tickets and of open or in-progress tickets.
3. The system counts the tickets created and resolved on each day of the period, in the help desk's time zone, a day without either as zeros, a ticket counted on the day it was last resolved; it shows the totals created and resolved in the period.
4. The system averages the time from creation to resolution of the tickets resolved in the period, overall and per priority in severity order.
5. The system shows each staff member's open and in-progress tickets now, and the tickets assigned to them that were resolved in the period with their average resolution time.
6. The system returns the dashboard: the counts, the day-by-day flow, the resolution times and the staff list; the staff busiest first, by open and in-progress tickets, then by name; every active staff member, and an inactive one only when they have open or in-progress tickets or resolved some in the period, labelled inactive; durations as days and hours ("2d 4h"), hours and minutes ("3h 15m") or minutes ("45m"), under a minute as "1m", and no duration as "—".

## Inputs
- period: the last 7, 30 or 90 days; required: none; invalid when: it ends before it starts, or the day-by-day flow would be longer than 366 days

## Extensions
- 1a. no period, or another one, is asked for -> report on the last 30 days
- 2a. there are no tickets at all -> show every count as zero
- 3a. a ticket was reopened and not resolved again -> do not count it as resolved; closing a ticket does not change its day
- 4a. no ticket was resolved in the period, overall or for a priority -> show no average there, as "—"
- 5a. an unassigned ticket -> count it for nobody
- *a. anyone but an administrator asks for analytics or opens the dashboard -> refuse

## Lifecycle
- none

## Entities
- none

## Out of scope
- the tickets, the categories and the staff themselves — `tickets`, `categories`, `staff`
- exporting the figures
- periods other than the last 7, 30 or 90 days

## Decisions
- record: the figures are computed by `tickets` and stated here, with the dashboard that shows them _(rejected: `analytics` keeping its own copy of the tickets)_
- record: a ticket counts as resolved on the day it was last resolved _(rejected: the first time; the day it was closed)_

## Open issues
- none
