# AGENTS.md

This file provides guidance to AI Agents when working with code in this repository.

## Build Commands
- **Full build with tests**: `./mvnw clean verify`
- **Single test class**: `./mvnw test -Dtest=com.example.MyTestClass`
- **Run application**: `./mvnw spring-boot:run`
- **Code formatting**: `./mvnw spotless:apply`
- **Docker image build**: `./mvnw clean compile spring-boot:build-image -DskipTests`

Use JDK 25 for every Maven call (`./mvnw -v` shows which one runs) and start Docker: the tests run PostgreSQL and
RabbitMQ in Testcontainers.

## Working Rules

- **What to do next** is in `docs/roadmap.md`; remove a step there when it is done.
- **Commit and push only when asked.** Never open a pull request upstream without asking.
- **Specs state what the code does.** A difference found on the way is a question for the user, not a silent change of
  the spec or the code. Requirement ids are never renumbered or reused.
- **Write the test first** and see it fail for the right reason.
- **Tests read as given/when/then**: named `givenX_whenY_thenZ`, with `// given`, `// when` and `// then` blocks, one
  action in the `when`, and assertions only on observable outcomes. A requirement's test has a `@DisplayName` that
  starts with its id.
- **Findings about the libraries** (Shadwick, fullstack4j, wicket-testkit, Wicket) go into `docs/migration-report.md`.

## Commit Message Guidelines

- **Format**: `type(scope): description`
- **Types**: `feat`, `fix`, `docs`, `style`, `refactor`, `test`, `chore`
- **Examples**:
  - `feat(auth): add JWT token refresh functionality`
  - `fix(api): handle null pointer in message service`
  - `test(ui): add component tests for login form`

## Wicket pages (Shadwick)

Every page is a Wicket page built with Shadwick (ported from Thymeleaf/Shadleaf, see `docs/migration-report.md`).
Thymeleaf remains only for the emails (`templates/email`).

## Business components (fullstack4j)

HelpDesk is a fullstack4j 0.8 application: Spring Boot, Wicket with the Shadwick add-on, Spring Modulith, and JPA on
PostgreSQL (the JPA add-on, with Spring Modulith's event publication registry). Every direct subpackage of
`dev.sivalabs.helpdesk` is a business component (BC), named after a capability, with its spec in its
`package-info.java` and its classes in `boundary`, `control` and `entity` only (Adam Bien's BCE).

- **`boundary`**: the pages and their markup, the facade the pages call (`Tickets`, `Staff`, `Categories`, …) with
  `@Transactional` and `@PreAuthorize`, listeners (Spring events, RabbitMQ, startup), the MCP tools, and the bean
  that mounts the pages (`TicketMounts`, a `WicketMounts`, which the starter calls). No other BC uses a boundary,
  except `shell`'s, which holds the shared layout.
- **`control`**: the logic, without transactions or authorization, which the caller's boundary brings. What other
  BCs call is here, exposed with `@NamedInterface("control")` on the package (`TicketDesk`, `StaffDirectory`,
  `UserAccounts`, `CategoryCatalog`, …).
- **`entity`**: JPA entities with their behaviour, repositories, and records. Records and events other BCs use carry
  a type-level `@NamedInterface` (`"entity"` or `"events"`); entities and repositories stay inside.
- No `*Service`, `*Impl`, `*Manager`, `*Creator`, `*Control` or `*Dto` names. An unknown id is the BC's own
  `…NotFoundException` (`@ResponseStatus(NOT_FOUND)`), in its control.
- The root package assembles the application: `Application`, the Spring configuration classes, and
  `HelpDeskWicketApplication`, which mounts only the error pages.
- `ArchitectureTests` runs Spring Modulith's `verify()` and `Fullstack4jRules`; fix what they report, never exclude.

- **`onInitialize` is the page's outline.** It creates the page's models, then adds the component tree in one
  expression that mirrors the markup, e.g. `add(card(form(name(), email(), mobile(), cancel(), save())))` or
  `add(addLink(), table(rows()), empty())`. No component is configured there. The constructor only passes
  `PageParameters` on; loading data and turning an unknown id into a 404 happen in `onInitialize`.
- **One factory method per component**, named after its `wicket:id`, returning `Component`. It holds that component's
  model, rules and behaviour, and a comment only where something needs explaining.
- **Containers take their children as arguments** (`form(Component... fields)`, `table(Component rows)`); a form adds
  its own `SwFormErrors`. A repeater's `populateItem` is a row's outline: `row.add(name(member), status(member), …)`.
- **Models are attached to the components that use them**, so those components detach them; a page overrides
  `onDetach` only for a model that no component holds.
- **Forms bind a `CompoundPropertyModel`** over a small mutable class whose fields are named like the use case's
  command's components, so `FieldErrors` can show a rejected command's violations next to the fields.
- **Shared pieces are in `shell.boundary`**: `HelpDeskPage` (layout, sidebar, breadcrumb, `idParameter()`),
  `PublicPage` (the layout for visitors: landing and sign-in), `Fields` (text, email, new password, tel, text area,
  select with a prompt), `AddLink`, `CancelLink`, `SaveButton`, `ActiveBadge`, `ToggleActiveForm`, `VisibleWhen`, `DateLabel` (`withTime` for date and time), `FieldErrors`,
  `SignedIn` (the principal, for use cases that take it; the user's name), `CsrfFields` (Spring's token, for forms
  that post to Spring Security). Move something there when a second page needs it.
- **Error pages are Shadwick's** (`/errors/403`, `/404`, `/500`), shown by the servlet container; HelpDesk words
  Shadwick's texts in `HelpDeskWicketApplication.properties`, which Shadwick reads before its own.
- **Wicket is wired by the Wicket Spring Boot starter**, which the fullstack4j starter brings (`wicket.*`
  properties): it registers `HelpDeskWicketApplication` (a Spring `@Component`) as the filter, injects `@SpringBean`s,
  and fits Wicket to Spring Security (CSRF for Wicket's calls, resource isolation, public Wicket resources).
- **Refusals and missing records are exceptions**: a page throws `AccessDeniedException` when the user may not open
  it, and lets the use case's not-found exception (`TicketNotFoundException` and the like, `@ResponseStatus(NOT_FOUND)`)
  through. The starter hands a
  refusal back to Spring Security (403, or sign-in for a visitor) and answers the other with 404.
- Page tests take a `WicketTester` parameter (the starter's `WicketTesterExtension`, on `BaseIT`), wrap it with
  `WicketTestkit.of(tester).sameOrigin()` so forms pass Wicket's resource isolation, and locate by label or
  `wicket:id`, so keep ids stable.
- **Sample data is test code**: `SampleData` creates residents, staff, and tickets in every status through the
  facades, signed in with `SignedInAs` as the person who may act, from the test starter's seeded `Faker` and
  `src/test/resources/faker/tickets.yml`. `TestApplication` (`./mvnw spring-boot:test-run`) starts with it and the
  sketch toolbar, on Testcontainers only; never seed the compose database. Requirement tests keep `test-data.sql` and
  literal values. Time comes from the `Clock` bean, which `SampleData` replaces with a `SampleClock`.
- **The system document**: `./mvnw verify -Dfullstack4j.docs` writes `target/fullstack4j-docs/` from the briefs in
  `docs/briefs/`, the specs and the test results, with screenshots from `ScreenTourTests` and
  `BlankSlateScreenTourTests` (Playwright; install the browser once with
  `./mvnw exec:java -e -Dexec.classpathScope=test -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"`).
  Add a tour stop for a new page with an id or a form state worth showing.
- The look is Shadwick's `siva` skin (`app.skin`, `APP_SKIN`), which brings the colors and the font too. Themes are
  `static/css/themes/<app.theme>.css`: shadcn tokens plus a few rules on Shadwick's `sw-` classes; `siva.css` holds only
  the rule for HelpDesk's own logo.
