# HelpDesk on Fullstack4j

[![Build](https://github.com/danielbartl/HelpDesk/actions/workflows/ci.yml/badge.svg?branch=fullstack4j-helpdesk)](https://github.com/danielbartl/HelpDesk/actions/workflows/ci.yml)

[HelpDesk](https://github.com/sivaprasadreddy/helpdesk) by Siva Prasad Reddy K., moved from Thymeleaf and htmx to
[Fullstack4j](https://fullstack4j.dev): pages in Java with [Apache Wicket](https://wicket.apache.org) and
[Shadwick](https://shadwick.dev), business components with
[Spring Modulith](https://spring.io/projects/spring-modulith). Shadwick's Siva skin comes from this application.

| Before: Thymeleaf and htmx | Now: Wicket and Shadwick |
|---|---|
| ![All tickets in the original HelpDesk](https://raw.githubusercontent.com/danielbartl/HelpDesk/0d6a44b0a10f178f47e85726a7122e2b8cfb18b8/docs/assets/tickets.png) | ![All tickets in this version](docs/assets/tickets.png) |

The [website](https://danielbartl.github.io/HelpDesk/) shows what changed and the
[system document](https://danielbartl.github.io/HelpDesk/system/index.html): every requirement with the test that proves
it, and every page. The [migration report](docs/migration-report.md) says what the move brought to light, and what the libraries learned
from it.

| Branch | What it holds |
|---|---|
| `fullstack4j-helpdesk` | this version |
| `main` | the original, as in the repository it was forked from |

## What it does
HelpDesk is a web application for raising, tracking and resolving maintenance and service requests in a gated community.
Residents report issues (a leaking pipe, a power outage, a broken lift) as tickets, which are assigned to staff members who work on them until they are resolved.
Administrators oversee the whole process and use analytics to monitor support performance.

![HelpDesk: track tickets, manage customers, monitor performance and provide great support](docs/assets/helpdesk-banner.png)

## Prerequisites
* JDK 25
* Docker and Docker Compose
* For live assistant responses, configure chat and embedding models. The default JVM configuration uses Ollama with `qwen3:8b` and `qwen3-embedding:0.6b`. Tests and documentation generation use in-process models.

## Docs
- [Application guide](docs/project.md) covers the three roles, assignment, ticket workflow and analytics.
- [Developer guide](docs/development.md) covers local setup, architecture, email delivery, AI configuration and MCP tools.
- [Generate the illustrated system document](docs/development.md#generate-the-system-document) with `./mvnw clean verify -Dfullstack4j.docs` and open `target/fullstack4j-docs/index.html`.
- [Roadmap](docs/roadmap.md) lists what is left to do, in order.
- [Original requirements checklist](docs/requirements.md) records the initial implementation plan. Current component specifications live in [the Java packages](src/main/java/dev/sivalabs/helpdesk).
- [Code review of revision `aa70f32`](docs/review.md) includes findings, evidence and suggested regression tests.

## Tech Stack
| Area             | Technologies                                    |
|------------------|-------------------------------------------------|
| Language         | Java                                            |
| Framework        | Spring Boot, Spring Modulith, Spring Security   |
| AI               | Spring AI, Ollama/OpenAI                        |
| Persistence      | Spring Data JPA, PostgreSQL, Flyway             |
| Messaging        | RabbitMQ                                        |
| Email            | JavaMail, Mailpit                               |
| Observability    | BootUI, OpenTelemetry, Grafana LGTM, Prometheus         |
| UI               | Apache Wicket, Shadwick                 |
| Build & Testing  | Maven, JUnit, Testcontainers, ArchUnit, Taikai  |
| DevOps & Tooling | Docker, Docker Compose, Mise, Renovate, GitHub Actions |

## Screenshots

| | |
|---|---|
| **Login**<br>![Login](docs/assets/login.png) | **Home**<br>![Home](docs/assets/home.png) |
| **All tickets (admin)**<br>![All tickets](docs/assets/tickets.png) | **Ticket details**<br>![Ticket details](docs/assets/ticket-details.png) |
| **New ticket with images**<br>![New ticket](docs/assets/create-ticket.png) | **AI assistant (RAG)**<br>![Assistant](docs/assets/assistant.png) |
| **Categories**<br>![Categories](docs/assets/categories.png) | **Staff**<br>![Staff](docs/assets/staff.png) |

**Analytics dashboard**

![Analytics dashboard](docs/assets/analytics.png)

## Local Development
For a disposable demo with sample tickets, start Docker and run the Maven wrapper with JDK 25.

```shell
./mvnw spring-boot:test-run
```

Open [HelpDesk](http://localhost:8080) and use the sketch toolbar to switch between administrator, resident and staff views. The demo uses Testcontainers and leaves the Compose database alone.

The `local` profile adds sample data to the configured database. A failed migration stops the startup and leaves the data alone. See [how to reset the local database](docs/development.md#reset-the-local-database).

This project uses [mise](https://mise.jdx.dev/) to install the required SDKs and run common tasks defined in `mise.toml`.

Install mise by following the [installation guide](https://mise.jdx.dev/getting-started.html) (ex: `brew install mise`).

```shell
# Trust the project's mise.toml (one-time)
$ mise trust

# Install the SDKs (Java 25 Temurin, Maven)
$ mise install

# List available tasks
$ mise tasks

# Format code and run tests
$ mise run format
$ mise run test

# Run verification checks
$ mise run verify

# Build docker image
$ mise run build_image

# Run application in docker container
$ mise run start
$ mise run stop
$ mise run restart
```

## Using the Application
Start the application, PostgreSQL, Mailpit, RabbitMQ and Grafana LGTM with `mise run start`. The [Docker stack](docker/compose.yml) leaves Ollama disabled. See the [configuration notes](docs/development.md#configure-the-assistant) before using the assistant.

These are the fixed ports for the Compose stack. Testcontainers assigns its own ports to supporting services.

| Service         | URL                      | Credentials       |
|-----------------|--------------------------|-------------------|
| HelpDesk        | http://localhost:8080    | see below         |
| Mailpit         | http://localhost:8025    | none              |
| RabbitMQ        | http://localhost:15672   | `guest` / `guest` |
| Grafana         | http://localhost:3000    | none (anonymous)  |

### Login credentials
| Role     | Email                     | Password |
|----------|---------------------------|----------|
| Admin    | `admin@gmail.com`         | `admin`  |
| Staff    | `ravi.staff@gmail.com`    | `secret` |
| Resident | `priya@gmail.com`         | `secret` |

The first migration creates the administrator. The staff and resident credentials above belong to the separate `local` SQL fixtures. The disposable demo has its own generated users.
With `mise run start` (the `docker` profile), sign in as the administrator and [set up the first accounts and assignments](docs/project.md#set-up-a-community). Treat the published credentials as development defaults and replace them before sharing an installation.

### Checking emails in Mailpit
The application sends email notifications on ticket events (created, assigned, status changed, etc.) to the concerned users.
For local delivery to Mailpit, check the [SMTP settings](docs/development.md#trace-a-notification). Mailpit captures mail for inspection.

1. Open http://localhost:8025.
2. Raise or update a ticket in HelpDesk.
3. The email appears in the Mailpit inbox; click it to see the HTML/text content, headers and recipients.

### Checking messages in RabbitMQ
Ticket events are published to RabbitMQ and consumed to deliver notifications.

1. Open http://localhost:15672 and log in with `guest` / `guest`.
2. **Exchanges** tab: view the exchanges the application publishes to and their bindings.
3. **Queues and Streams** tab: click a queue to see its message rates, ready/unacknowledged counts and consumers.
4. To inspect messages, open a queue, expand **Get messages** and click **Get Message(s)**.
   Messages are usually consumed immediately, so the queue is often empty; watch the message-rate charts while you create a ticket.
   (Getting messages with the default *Nack message requeue true* mode leaves them in the queue.)

### Viewing telemetry in Grafana
The application exports traces, metrics and logs over OTLP to the Grafana LGTM stack (Tempo, Prometheus/Mimir, Loki).

1. Open http://localhost:3000.
2. Go to **Explore** (compass icon) and pick a data source:
   - **Tempo**: traces. Use *Search* and filter by service name `helpdesk` to see HTTP requests, DB queries and RabbitMQ publish/consume spans.
   - **Prometheus**: metrics. Use the metric browser and search for `http_server_requests` or `jvm_` to find request and JVM metrics (exact names depend on the OTLP export units).
   - **Loki**: logs. Query `{service_name="helpdesk"}` to see the application logs; click a log line's trace ID to jump to the trace.
3. **Drilldown** (Metrics, Logs, Traces) in the left menu offers query-less exploration of the same data.
