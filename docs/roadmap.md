# Roadmap

What is left to do on HelpDesk, in order, as of 2027-01-01. The work happens on the branch `feat/fullstack4j-0.8`.
Remove a step when it is done; the specs, the briefs and the git history record the rest.

## Next steps

1. **A ticket submitted twice makes one ticket**, for example by a double click (decided on 2027-01-01, in the
   [brief](briefs/tickets-brief.md)). The save button becomes Shadwick's submit button, which ignores a repeated click
   from Shadwick 0.4.1 on. It waits for that release. Then the spec and a test.
2. **README screenshots.** Those in `docs/assets` are from 2026-12-04, before the pages moved to Wicket and Shadwick.
   The [system document](development.md#generate-the-system-document) takes current ones.
3. **Older tests in given/when/then**: `AuthorizationTests` and `TimeZoneTests`.

**Before a deployment:** drain the RabbitMQ notifications queue, or accept losing the emails still in it. The reason is
in the [migration report](migration-report.md#helpdesk-temporary-state-to-clean-up).

## To decide

- When the community documents can't be loaded at the start, because the AI model can't be reached, the assistant says
  that it doesn't know the answer until the next start. Should it load them as soon as the model is back?

## Decisions that still apply

- PostgreSQL with JPA and Flyway, not MongoDB.
- Business components follow BCE on Spring Modulith ([design note](bce-on-modulith.md)).
- JobRunr is deferred until something needs durable background jobs; Spring Modulith and `@Scheduled` cover today's.
- A notification may rarely arrive twice rather than get lost.
- Deactivated residents and staff members are signed out at once and get no emails.

The decisions about a single capability are in its brief, under `## Decisions`.
