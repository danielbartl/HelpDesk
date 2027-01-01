# HelpDesk code review

Reviewed revision `aa70f32` on 18 December 2026. The review covered ticket handling, assistant drafts, staff handover, notification delivery, database startup and logging. These findings describe that revision. No application behavior changed as part of the review.

## High priority

### A failed local migration can erase the configured schema

**Fixed after the review.** `FlywayConfig` is gone, so a failed migration stops the startup. [LocalMigrationTests](../src/test/java/dev/sivalabs/helpdesk/LocalMigrationTests.java) reproduced the data loss and now checks that an existing row survives.

`FlywayConfig` enables cleaning under the `local` profile. The exception handler calls `flyway.clean()` after any migration exception and then migrates again. A configuration pointing at a populated database can therefore lose data even for a migration validation error.

Let migration errors stop startup and keep any reset operation explicit. Test with a disposable schema and a failed migration, checking that a pre-existing row survives. This finding comes from code inspection. No destructive migration was run.

### SQL logging records private values

**Fixed after the review.** The query logger is off by default. [SqlLoggingTests](../src/test/java/dev/sivalabs/helpdesk/SqlLoggingTests.java) creates an account and checks the log for its email address and password hash.

[application.properties](../src/main/resources/application.properties#L21) enables parameter logging at DEBUG by default. During verification the query logger printed sample email addresses and BCrypt password hashes from user inserts. The same configuration applies outside the test profile.

Disable query parameter logging by default. If developers need it, enable it only for disposable fixtures. Check captured logs during account creation for the absence of the email and encoded password.

### Staff can receive ticket details after deactivation

**Fixed after the review.** Deactivated users are left out of the recipients, residents included. The handover test now asserts the exact recipients.

[TicketNotifications](../src/main/java/dev/sivalabs/helpdesk/notifications/control/TicketNotifications.java#L72) includes the previous assignee on a handover. [UserAccounts](../src/main/java/dev/sivalabs/helpdesk/users/control/UserAccounts.java#L87) returns contacts regardless of active status. In the integration run, the outgoing recipient list included the deactivated worker alongside the reporter and replacement. The test mocks the final email sender.

The [notification brief](briefs/notifications-brief.md) excludes deactivated recipients. Filter inactive accounts when building the recipient list and keep names available for the message body. Strengthen the [handover test](../src/test/java/dev/sivalabs/helpdesk/notifications/TicketNotificationTests.java#L219) to assert the exact recipients. Retain the previous active assignee on ordinary reassignments.

## Medium priority

### Concurrent draft confirmations can create duplicate tickets

**Fixed after the review.** A request claims the draft before it creates the ticket, and the conversation mentions the ticket only after the commit. The claim is kept in the session's conversation, so it holds for one application instance. Tests cover simultaneous requests and a retry after a rollback (R3.6, R3.10).

[HelpAssistant](../src/main/java/dev/sivalabs/helpdesk/assistant/control/HelpAssistant.java#L166) checks for an existing ticket, creates one and then records its ID. [Conversation](../src/main/java/dev/sivalabs/helpdesk/assistant/entity/Conversation.java#L74) synchronizes each access separately. In an isolated check, two concurrent confirmations of the same draft reached a stubbed ticket creator twice and retained only one ID. The [R3.6 test](../src/test/java/dev/sivalabs/helpdesk/assistant/AssistantTests.java#L389) covers sequential retries.

Make the draft ID an idempotency key in the creation transaction. Test simultaneous confirmation and a retry after rollback. Only a committed ticket should appear in the conversation.

### A broker outage can lose notifications

**Fixed after the review.** An event counts as sent only when RabbitMQ confirms it. Spring Modulith's event publication registry keeps the others, and the relay sends them again every minute, also after a restart (R10.4). Tests stop the broker while a ticket is created and restore the state a crash leaves behind. In rare cases an email can arrive twice, which the [notifications brief](briefs/notifications-brief.md) accepts.

[TicketEventRelay](../src/main/java/dev/sivalabs/helpdesk/tickets/boundary/TicketEventRelay.java#L36) catches a send failure and returns normally. The ticket stays committed. Since the event never reached RabbitMQ, the notification queue's retry and dead-letter policies cannot recover it.

If delivery must survive an outage, preserve failed publications for retry and handle duplicate delivery. Test by committing a ticket with the broker unavailable and checking for delivery after recovery. The outage scenario was reviewed in code.

### Saving unchanged details publishes an update

**Fixed after the review.** An update that differs only in surrounding whitespace or line endings changes and publishes nothing (R7.7).

[TicketDesk.updateTicket](../src/main/java/dev/sivalabs/helpdesk/tickets/control/TicketDesk.java#L314) emits a `TicketUpdatedEvent` on every accepted save. An isolated check using the existing title, description, priority and category captured one update event. This can trigger unnecessary email. The [R10.3 test](../src/test/java/dev/sivalabs/helpdesk/tickets/TicketsTests.java#L1389) covers unchanged assignment.

Compare the normalized values before publishing. Add a test for saving the same details, including a change consisting only of surrounding whitespace.

## Verification

`./mvnw clean verify -Dfullstack4j.docs` passed all 403 tests, including architecture checks and both browser tours. JaCoCo reported 2,731 of 2,836 lines covered (96.3%). The two isolated checks above used temporary test doubles outside the repository and are separate from that total.

The generated report lists `notifications`, `knowledgebase` and `users` without numbered specifications. Those components have tests, but the report cannot map them to requirement IDs. The [developer guide](development.md) describes the implemented behavior.
