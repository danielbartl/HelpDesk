# Roadmap

What is left to do on HelpDesk, in order, as of 2027-01-01. The work happens on the branch `fullstack4j-helpdesk`.
Remove a step when it is done; the specs, the briefs and the git history record the rest.

## Next steps

None: everything decided is built.

**Before a deployment:** drain the RabbitMQ notifications queue, or accept losing the emails still in it. The reason is
in the [migration report](migration-report.md#helpdesk-temporary-state-to-clean-up).

## Decisions that still apply

- PostgreSQL with JPA and Flyway, not MongoDB.
- Business components follow BCE on Spring Modulith ([design note](bce-on-modulith.md)).
- JobRunr is deferred until something needs durable background jobs; Spring Modulith and `@Scheduled` cover today's.
- A notification may rarely arrive twice rather than get lost.
- Deactivated residents and staff members are signed out at once and get no emails.

The decisions about a single capability are in its brief, under `## Decisions`.
