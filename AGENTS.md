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

The UI is moving slice by slice from Thymeleaf/Shadleaf to Wicket with Shadwick (`docs/migration-report.md`). Ported
slices use BCE packages: pages live in `<slice>.boundary`, their markup in `src/main/resources` under the same package.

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

## Shadleaf (Thymeleaf UI components)

- The pages not ported yet use Shadleaf: UI components as Thymeleaf tags with the `sl:` prefix
  (`xmlns:sl="https://shadleaf.dev/sl"`), rendered on the server. Not React: no JSX, no Radix, no `asChild`.
- Docs as Markdown: https://shadleaf.dev/<version>/llms.txt. Read the component's page
  (`.../components/<name>.md`) before using a component; it ends with the attribute table.
- An attribute that is not a prop passes through to the HTML silently, so a misspelt prop does nothing.
  Use only the props in the attribute table; `th:<prop>="${...}"` sets one from an expression.
- Change a component's look with its props (`variant`, `size`, `border`, ...), not with utility classes:
  the library's stylesheet defines none. `class` is appended to the component's own class.
- A link that looks like a button is `<sl:button as="a" th:href="@{/x}">`. `<sl:button>` renders
  `type="button"`: write `type="submit"` on the one that submits a form.
- Forms: `th:object` on the `<form>`, `th:field` on `<sl:field>` (its label, control and errors share it),
  `<sl:form-errors/>` before the fields. To validate as the user types (htmx 4 only), use
  `<sl:form th:validate="@{/x/validate}">` and an endpoint that renders the same form; no rules in JavaScript.
- Dialogs and sheets need an `id` and open from any button with `commandfor="<id>" command="show-modal"`
  (`command="close"` closes). There are no trigger or close parts. Menus and popovers open with
  `<sl:dropdown-menu-trigger>` / `<sl:popover-trigger>` or `popovertarget`.
- Icons: `<sl:icon name="...">` with Lucide names. An icon-only button (`size="icon"`, `icon-sm`, ...)
  needs an `aria-label`; rendering fails without one.
- Charts: `<sl:chart th:data="${rows}" label="...">` with parts (`sl:chart-x-axis key="month"`,
  `sl:chart-bar key="desktop" th:label="#{...}"`). No `ChartConfig` and no formatter functions: labels and
  colours go on the series parts, number and date formats are names (`format="month-short"`).
- Rendering fails with a message on a wrong prop value, a missing required prop or a missing accessible
  name: render every page you change (run the tests or load the page) and fix what it reports.
- With `hx-boost` on `<body>`, every boosted page load sends `HX-Request`: return a fragment only when the
  request targets one (see the "Application shell" guide, "With htmx").
- CSS: `standalone` (the default). The application does not compile Tailwind, so utility classes do nothing; style the application's own markup in its own stylesheet.
- Alpine: `bundled` (the default). Shadleaf loads and starts Alpine.js; never add another Alpine script. Register the application's own `Alpine.data` on `alpine:init`, in a script before the `sl/layout :: assets` fragment.

For Shadleaf docs refer https://shadleaf.dev/current/llms.txt
