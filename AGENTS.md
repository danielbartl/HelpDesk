# AGENTS.md

This file provides guidance to AI Agents when working with code in this repository.

## Build Commands
- **Full build with tests**: `./mvnw clean verify`
- **Single test class**: `./mvnw test -Dtest=com.example.MyTestClass`
- **Run application**: `./mvnw spring-boot:run`
- **Code formatting**: `./mvnw spotless:apply`
- **Docker image build**: `./mvnw clean compile spring-boot:build-image -DskipTests`

## Commit Message Guidelines

- **Format**: `type(scope): description`
- **Types**: `feat`, `fix`, `docs`, `style`, `refactor`, `test`, `chore`
- **Examples**:
  - `feat(auth): add JWT token refresh functionality`
  - `fix(api): handle null pointer in message service`
  - `test(ui): add component tests for login form`

## Wicket pages (Shadwick)

Every page is a Wicket page built with Shadwick (ported from Thymeleaf/Shadleaf, see `docs/migration-report.md`).
Slices use BCE packages: pages live in `<slice>.boundary`, their markup in `src/main/resources` under the same package.
Thymeleaf remains only for the emails (`templates/email`).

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
  Shadwick's texts in `ShadwickTexts.properties`, which is read before a component's own properties.
- **Refusals and missing records are exceptions**: a page throws `AccessDeniedException` when the user may not open
  it, and lets the use case's `ResourceNotFoundException` through; `HelpDeskExceptionMapper` answers 403 and 404.
- Page tests use wicket-testkit with `BrowserLikeWicketTester` and locate by label or `wicket:id`, so keep ids stable.
- Themes are `static/css/themes/<app.theme>.css`: shadcn tokens plus a few rules on Shadwick's `sw-` classes. The
  skin (`app.skin`, `APP_SKIN`) picks Shadwick's component shapes.
