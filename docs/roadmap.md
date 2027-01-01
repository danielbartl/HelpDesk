# Roadmap

What is left to do on HelpDesk, in order, as of 2027-01-01. The work happens on the branch `feat/fullstack4j-0.8`.
Remove a step when it is done; the specs, the briefs and the git history record the rest.

## Next steps

1. **Spec for `users`.** It has no numbered requirements yet. Cover sign-in, refusing deactivated accounts, signing
   them out at once (so far stated only in `residents` R5.2 and `staff` R4.5), and the permissions in `AccessPolicy`.
   Each requirement gets a test.
2. **Spec for `knowledgebase`**, in the same way.
3. **Open issues in the [briefs](briefs).** Each needs a decision first, then the spec and a test:
   - `categories`: deactivating or activating a category that does not exist, and repeating either one
   - `staff`: deactivating or activating a staff member who does not exist
   - `tickets`: a ticket submitted twice, for example by a double click
   - system brief: why self-registration is out of scope
4. **README screenshots.** Those in `docs/assets` are from 2026-12-04, before the pages moved to Wicket and Shadwick.
   The [system document](development.md#generate-the-system-document) takes current ones.
5. **Older tests in given/when/then**: `AccessPolicyTests`, `AuthorizationTests`, `KnowledgeBaseTests`,
   `MarkdownSectionsTests` and `TimeZoneTests`. The first and the two knowledge base tests fit into steps 1 and 2.

**Before a deployment:** drain the RabbitMQ notifications queue, or accept losing the emails still in it. The reason is
in the [migration report](migration-report.md#helpdesk-temporary-state-to-clean-up).

## To decide

- `TicketNotifications` logs the recipients' email addresses at INFO.
- The `event_publication` table keeps completed events, including the text of comments. Spring Modulith can delete them
  on completion.
- Someone who is deactivated and activated again before their browser sends another request stays signed in.

## Decisions that still apply

- PostgreSQL with JPA and Flyway, not MongoDB.
- Business components follow BCE on Spring Modulith ([design note](bce-on-modulith.md)).
- JobRunr is deferred until something needs durable background jobs; Spring Modulith and `@Scheduled` cover today's.
- A notification may rarely arrive twice rather than get lost.
- Deactivated residents and staff members are signed out at once and get no emails.

The decisions about a single capability are in its brief, under `## Decisions`.
