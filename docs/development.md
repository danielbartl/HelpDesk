# HelpDesk developer guide

For the user workflow, see the [application guide](project.md). For an illustrated reference to the running application, [generate the system document](#generate-the-system-document).

## Choose a local setup

Use JDK 25 with the included Maven wrapper. Check the Java version with `./mvnw --version` and start Docker before running the application or the integration tests.

| Goal | Command | Services and data |
| --- | --- | --- |
| Explore the roles with sample tickets | `./mvnw spring-boot:test-run` | [TestApplication](../src/test/java/dev/sivalabs/helpdesk/TestApplication.java) disables Compose and starts disposable Testcontainers. Switch roles with the sketch toolbar. |
| Run HelpDesk on the host | `./mvnw spring-boot:run` | Spring Boot starts the dependencies in [compose.yml](../compose.yml). With `start_only` they keep running after the JVM exits. Use `docker compose stop` to stop them. |
| Run the whole stack in containers | `mise run start` | Builds the image and starts [docker/compose.yml](../docker/compose.yml) with the `docker` Spring profile. See [mise tasks and service URLs](../README.md#local-development). |

Open [localhost:8080](http://localhost:8080). The two Compose configurations publish the same host ports, so run one at a time. A fresh database gets an administrator and seven categories from [Flyway migrations](../src/main/resources/db/migration). The [demo fixture](../src/test/java/dev/sivalabs/helpdesk/SampleData.java) adds four staff members, eight residents and 24 tickets through the application facades. To try the initial setup in a disposable database, run the demo without those additions.

```sh
./mvnw spring-boot:test-run -Dspring-boot.run.arguments=--fullstack4j.sample-data=empty
```

The separate `local` profile loads SQL fixtures into the configured database, so keep it off any database that should not contain sample accounts. Use Testcontainers for sample data.

### Reset the local database

A failed migration stops the startup under every profile and leaves the data alone. If you changed a migration that had already run and don't need the data, delete the database container with its volume. The next `./mvnw spring-boot:run` creates an empty one and migrates it.

```sh
docker compose rm --stop --force --volumes postgres
```

## Generate the system document

Install Playwright's Chromium once for the version in the build. Then run verification with the documentation flag from the repository root.

```sh
./mvnw exec:java -Dexec.classpathScope=test \
  -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"
./mvnw clean verify -Dfullstack4j.docs
```

Open `target/fullstack4j-docs/index.html` in a browser. Copy the entire `fullstack4j-docs` directory to share it offline. The [website](../site/README.md) shows it next to the story of the migration. Maven's `clean` removes these generated files.

| Output | How to use it |
| --- | --- |
| `target/fullstack4j-docs/architecture.html` | Follow dependencies and open the page for any business component. |
| `target/fullstack4j-docs/gaps.html` | Check which components lack numbered requirements, which requirements lack passing tests and which questions remain in the briefs. |
| `target/fullstack4j-docs/screens.tsv` and `screens/` | Match each browser visit to a persona, URL, outcome and screenshot. Redirects and refusals are expected for some roles. |
| `target/spring-modulith-docs/all-docs.adoc` | Read the module reference with its adjacent AsciiDoc and PlantUML files. |
| `target/surefire-reports/` and `target/site/jacoco/index.html` | Inspect individual test results and line coverage. The build requires at least 75% line coverage. |

The generator reads [the briefs](briefs/), component specifications in `package-info.java` and test outcomes. Briefs record the original intent. The component specs define the current requirements. [SpecTraceabilityTests](../src/test/java/dev/sivalabs/helpdesk/SpecTraceabilityTests.java) matches identifiers such as `R5.1` to test display names within each component. A match tells you a test exists for that requirement. Read its assertions to see which cases it covers.

[ScreenTourTests](../src/test/java/dev/sivalabs/helpdesk/ScreenTourTests.java) exercises populated screens and specific forms. [BlankSlateScreenTourTests](../src/test/java/dev/sivalabs/helpdesk/BlankSlateScreenTourTests.java) captures the initial state. Add a tour stop for a page that needs an ID or a particular form state. Both tours use the [test models](../src/test/java/dev/sivalabs/helpdesk/TestAiConfig.java) and need no live AI provider.

## Follow a request through the application

HelpDesk runs as one Spring Boot application. Spring Modulith checks the dependencies between its [business components](../src/main/java/dev/sivalabs/helpdesk). Wicket and Shadwick render the pages. Thymeleaf renders [email templates](../src/main/resources/templates/email).

1. A component's `boundary` mounts pages and handles input. For example, [TicketMounts](../src/main/java/dev/sivalabs/helpdesk/tickets/boundary/TicketMounts.java) maps `/tickets/new` to `NewTicketPage`. The page builds a command with the signed-in user's ID.
2. The [Tickets facade](../src/main/java/dev/sivalabs/helpdesk/tickets/boundary/Tickets.java) starts the transaction and checks creation rights using [AccessPolicy](../src/main/java/dev/sivalabs/helpdesk/users/control/AccessPolicy.java). Record-level checks use the reporter and assignee IDs.
3. In `control`, [TicketDesk](../src/main/java/dev/sivalabs/helpdesk/tickets/control/TicketDesk.java) validates the category and attachments, asks the staff directory for eligible people, compares workloads and saves the ticket. Other components call exposed controls within their own transactions.
4. The `entity` package owns the JPA entities, repositories and records. Ticket rows reference category and user IDs. PostgreSQL holds comments and attachment bytes in separate tables. Flyway manages the schema and Hibernate validates it.
5. The ticket event goes to RabbitMQ after commit. The staff deactivation listener hands over open work inside the deactivation transaction.

| Components | Responsibility |
| --- | --- |
| `home`, `shell` | Landing page, role shortcuts, sign-in page, layout, shared form controls and navigation |
| `users`, `residents`, `staff` | Accounts and permissions, resident and staff profiles, category assignments and staff activation |
| `categories`, `tickets` | Work categories, ticket workflow, assignment, comments, images, MCP tools and statistics |
| `analytics`, `notifications` | Administrator dashboard and asynchronous email delivery |
| `knowledgebase`, `assistant` | Document indexing and retrieval, session conversation and ticket drafts |

[ArchitectureTests](../src/test/java/dev/sivalabs/helpdesk/ArchitectureTests.java) checks module boundaries and fullstack4j conventions. Run `./mvnw test -Dtest=TicketsTests` for one suite or `./mvnw clean verify` for normal verification without the browser tours.

## Configure the application

[application.properties](../src/main/resources/application.properties) imports an optional `.env.properties` from the working directory. Supply overrides there or in the JVM environment. For a container, pass the values to the `helpdesk` service in its Compose configuration.

| Setting | Purpose |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection when no service connection overrides it |
| `SPRING_RABBITMQ_HOST`, `SPRING_RABBITMQ_PORT`, `SPRING_RABBITMQ_USERNAME`, `SPRING_RABBITMQ_PASSWORD` | RabbitMQ connection |
| `APP_TIMEZONE` | Date display, dashboard day boundaries and the database session zone. Defaults to `Asia/Kolkata`. |
| `app.theme`, `APP_SKIN` | [Theme stylesheet](../src/main/resources/static/css/themes) and Shadwick's skin, the component shapes. Both default to `siva`; that skin brings HelpDesk's colors and font. The other themes go with `vega`, or `maia` for `orchard`. |
| `TELEMETRY_ENABLED`, `TRACING_ENABLED` | OpenTelemetry and tracing switches. The JVM defaults are off. The container stack enables both. |

The log shows SQL statements without their values. To see the bound values too, set `jdbc.datasource-proxy.query.enable-logging=true`, but only on a database with sample data, because they include email addresses and password hashes. Revisions before this default changed logged them, so treat older application logs and test reports as sensitive.

## Trace a notification

[TicketEventRelay](../src/main/java/dev/sivalabs/helpdesk/tickets/boundary/TicketEventRelay.java) publishes to the topic exchange `helpdesk.tickets`. The routing keys are `ticket.created`, `ticket.assigned`, `ticket.status-changed`, `ticket.updated` and `ticket.comment-added`.

- If the message never reaches RabbitMQ, check the application logs for `Could not publish`. The ticket stays committed and the relay sends the event again every minute (`helpdesk.tickets.resend-interval`) until RabbitMQ confirms it, also after a restart. To see what is waiting, query `select event_type, status, completion_attempts, publication_date from event_publication`; an event is deleted once it was sent. In rare cases an event, and so its email, arrives twice.
- Check the `helpdesk.notifications.ticket-events` queue, bound to `ticket.#`. After listener retries are exhausted, inspect `helpdesk.notifications.ticket-events.dlq`.
- [TicketNotifications](../src/main/java/dev/sivalabs/helpdesk/notifications/control/TicketNotifications.java) looks up the reporter and assignee, plus the previous assignee on reassignment. It excludes the actor from direct recipients. The configured administrator address receives a copy or becomes the sole recipient if nobody else remains. Deactivated users get no email, but the message still names them.
- Set `NOTIFICATIONS_FROM`, `NOTIFICATIONS_CC` and `APP_BASE_URL` for the sender, administrator and ticket links. Configure SMTP with `EMAIL_HOST`, `EMAIL_PORT`, `EMAIL_USERNAME` and `EMAIL_PASSWORD`.

For the bundled local Mailpit service, use port 1025 and open [the inbox](http://localhost:8025). The host is `127.0.0.1` from the JVM on the host or `mailpit` from the application container. The application defaults require STARTTLS and SMTP authentication. For a local Mailpit instance without either, set `SMTP_TLS_ENABLE=false`, `SMTP_TLS_REQUIRED=false` and `spring.mail.properties.mail.smtp.auth=false` in the application's local configuration.

## Configure the assistant

The JVM defaults to Ollama at `http://localhost:11434`. Use `SPRING_AI_OLLAMA_BASE_URL`, `OLLAMA_CHAT_MODEL` and `OLLAMA_EMBEDDING_MODEL` to change the endpoint or models. To use the defaults, pull both models on the machine running Ollama.

```sh
ollama pull qwen3:8b
ollama pull qwen3-embedding:0.6b
```

Chat and embeddings have separate providers. To use OpenAI for both, set `SPRING_AI_MODEL_CHAT=openai` and `SPRING_AI_MODEL_EMBEDDING=openai`, then supply `OPENAI_API_KEY` through the environment. The Docker stack defaults chat to OpenAI and leaves embeddings on Ollama at `http://ollama:11434`, with the Ollama service commented out. Supply a reachable model endpoint or explicitly configure both providers in the container.

At startup, the knowledge base splits [community documents](../src/main/resources/knowledge-base) at `##` headings and embeds the sections in memory. An embedding failure leaves the application running, with the sections loaded until then, and loading is tried again every minute (`helpdesk.knowledge-base.retry-interval`). Once the provider is back, the log says `Knowledge base loaded`. The assistant sends up to four retrieved sections and the last ten non-error turns to the chat model. A draft requires the user's confirmation.

## Use the ticket tools

Connect an MCP client to `/mcp` using Streamable HTTP and HTTP Basic with the user's HelpDesk email and password. The endpoint is stateless. [TicketMcpTools](../src/main/java/dev/sivalabs/helpdesk/tickets/boundary/TicketMcpTools.java) uses the caller's role and ticket visibility.

| Tool | Arguments | Result |
| --- | --- | --- |
| `list_categories` | None | Active categories and IDs |
| `list_tickets` | Optional `status`, `page` | Visible tickets, 20 per page starting at page 0 |
| `get_ticket` | `ticketId` | Details and comments |
| `create_ticket` | `title`, `description`, `priority`, `categoryId` | Creates a ticket immediately for a resident or administrator |
| `add_comment` | `ticketId`, `content` | Updated comment list |
| `change_ticket_status` | `ticketId`, `status` | Updated ticket for the assignee or administrator |
| `assign_ticket` | `ticketId`, `staffId` | Updated ticket for an administrator |

Use `OPEN`, `IN_PROGRESS`, `RESOLVED` or `CLOSED` for status and `LOW`, `MEDIUM`, `HIGH` or `CRITICAL` for priority. See the [workflow table](project.md#report-and-resolve-a-problem) for valid moves.
