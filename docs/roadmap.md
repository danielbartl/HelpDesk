# Roadmap

What is left to do on HelpDesk, in order, as of 2027-01-01. The work happens on the branch `feat/fullstack4j-0.8`.
Remove a step when it is done; the specs, the briefs and the git history record the rest.

## Next steps

1. **Spec for `knowledgebase`.** It has no numbered requirements yet. Each one gets a test.
2. **Decided on 2027-01-01, still to be specified, tested and, where it says so, built.** The first four close the open
   issues in the [briefs](briefs).
   - `categories` and `staff`: deactivating or activating one that does not exist is reported as not found, as today
   - `categories`: repeating either one changes nothing, as today
   - `tickets`: a ticket submitted twice, for example by a double click, makes one ticket. To build: the save button
     becomes Shadwick's submit button, from Shadwick 0.4.1 on.
   - system brief: self-registration is out of scope because only the administrator knows who lives or works in the
     community
   - `notifications`: the log names the ticket and how many people get the email, not their addresses. To build.
   - `tickets`: an event is deleted from the `event_publication` table once it was sent, because it holds private text
     such as comments. To build.
3. **README screenshots.** Those in `docs/assets` are from 2026-12-04, before the pages moved to Wicket and Shadwick.
   The [system document](development.md#generate-the-system-document) takes current ones.
4. **Older tests in given/when/then**: `AuthorizationTests`, `KnowledgeBaseTests`, `MarkdownSectionsTests` and
   `TimeZoneTests`. The two knowledge base tests fit into step 1.

**Before a deployment:** drain the RabbitMQ notifications queue, or accept losing the emails still in it. The reason is
in the [migration report](migration-report.md#helpdesk-temporary-state-to-clean-up).

## To decide

- An initial password over 72 bytes fails with a server error, because BCrypt takes no more. Should the form refuse it,
  with a message?
- Someone who is signed in while an administrator changes their name or email sees the old ones until they sign in
  again.
- `UserAccounts` trims the name when an account is changed, but not when it is created. The forms trim it, so nobody
  has met this.

## Decisions that still apply

- PostgreSQL with JPA and Flyway, not MongoDB.
- Business components follow BCE on Spring Modulith ([design note](bce-on-modulith.md)).
- JobRunr is deferred until something needs durable background jobs; Spring Modulith and `@Scheduled` cover today's.
- A notification may rarely arrive twice rather than get lost.
- Deactivated residents and staff members are signed out at once and get no emails.

The decisions about a single capability are in its brief, under `## Decisions`.
