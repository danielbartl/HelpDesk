# Migration report: Thymeleaf/Shadleaf → Wicket/Shadwick (fullstack4j, BCE)

Features, improvements and bugs found while porting the HelpDesk UI, for the libraries they belong to. Each entry
says what happened in HelpDesk and what would fix it. Kept up to date slice by slice.

**Status:** done. Every page is a Wicket page: `categories` (spike), `residents`, `staff`, `tickets`, `analytics`,
`assistant`, and `home` and `shell` (landing, home, sign-in and error pages). Shadleaf, htmx and the Thymeleaf
layouts are gone; Thymeleaf renders only the emails.

Versions in use: Spring Boot 4.2.1, Spring Modulith 2.2.0, Wicket 11.1.0 (was 11.0.0), Shadwick 0.4.1 (was 0.3.0), the
Wicket Spring Boot starter 0.4.0 (was wired by hand), wicket-testkit 0.5.0 (was 0.4.0), the fullstack4j
starters 0.8.2 (0.7.0 couldn't be used, see F1) and the fullstack4j skill, JDK 25.

## fullstack4j

**Status (2026-12-17):** the Wicket Spring Boot starter 0.4.0 (Wicket 11.1, Spring Boot 4.2), which the fullstack4j
starter builds on, closes F2 (it brings Objenesis), F3 (a filter name per context), F5 and F5a (with Spring Security
it exempts Wicket's listener calls from CSRF, installs the resource isolation listener, makes Wicket's resources
public and hands refusals back to Spring Security), F6a (`@ResponseStatus` and `ResponseStatusException` answer with
their status) and F8 for `wicket-*` jars, and documents F6. HelpDesk now uses it directly and lost `WicketConfig`'s
filter, the CSRF exemption and its path list, `HelpDeskExceptionMapper` and the Objenesis dependency; only the error
page mapping and the DevTools line for Shadwick's jar stay. F1, F4, F7 and F9 remain, for the fullstack4j starter and
skill.

**Status (2026-12-18):** the fullstack4j starter 0.8.0 and its skill close the rest. F1: one starter on Wicket 11.1 and
Spring Boot 4.2, with add-ons for MongoDB, JPA, Wicket Oat and Shadwick whose versions the `fullstack4j-dependencies`
BOM pins. F4: business components in BCE shape are the starter's only layout, checked by `Fullstack4jRules`. F7 and F9:
the skill is on Wicket 11 (JDK 25 or later), mentions Shadwick and shows the page shape. HelpDesk now uses the starter
with the JPA and Shadwick add-ons, every component is in BCE shape,
and its own BCE rules and the DevTools line for Shadwick's jar are gone. The JPA add-on brings Spring Modulith's event
publication registry, whose table `V006__create_event_publication_table.sql` creates.

**Status (2026-12-18, later):** 0.8.0 also brings interface first, and HelpDesk uses it. The briefs moved to
`docs/briefs/`. `SampleData` (test code) fills the Testcontainers database through the facades, signed in as the
person who may act, with Datafaker's seeded `Faker` and HelpDesk's words in `faker/tickets.yml`; a `SampleClock`
spreads the month, which needed time from a `Clock` bean (JPA auditing's `DateTimeProvider` and `TicketDesk`'s status
times). `./mvnw spring-boot:test-run` starts with it and the sketch toolbar (sign in as resident, staff member or
administrator). `./mvnw verify -Dfullstack4j.docs` writes the system document to `target/fullstack4j-docs`, with
screenshots from `ScreenTourTests` and `BlankSlateScreenTourTests` (Playwright, test scope). The new rule that every
facade method has a caller found nothing in HelpDesk. The document shows one gap: `notifications` has no
requirements.

**Status (2026-12-18, after the release):** HelpDesk is on the released 0.8.0, without code changes. The fullstack4j skill, the Shadwick skill
and the brief skills now come from the fullstack4j marketplace (`.claude/settings.json`) instead of copies in
`.claude/skills`. The system document lists three components without a spec: `notifications`, `knowledgebase` and
`users`.

**Status (2027-01-01):** HelpDesk is on 0.8.1, without code changes. Its BOM no longer overrides the library versions of
the application's Spring Boot release. That never showed here, because HelpDesk and 0.8.0 were both on Spring Boot 4.2.0. HelpDesk then moved to 4.2.1, and all
of Spring's libraries followed. `notifications` has its spec now, from its brief, and `users` and `knowledgebase` have theirs, from the code.

**Status (2027-01-01, later):** HelpDesk is on 0.8.2, without code changes. 0.8.2 pins Shadwick 0.4.1, so HelpDesk no longer
names a version of its own. The system document now draws who does what, and what each component keeps.

### F1 — Starters can't be used with Shadwick or with JPA (improvement)
`fullstack4j-spring-boot-starter` 0.7.0 brings MongoDB, Wicket Oat 0.6.0 and `dev.jbaby:wicket-spring-boot-starter`
0.3.0, all on Wicket 10.11.0. Shadwick needs Wicket 11, and HelpDesk keeps PostgreSQL/JPA, so the starters can't be
used. They are built on Spring Boot 4.1.1; HelpDesk runs 4.2.0. HelpDesk therefore wires Wicket by hand (`WicketConfig`, `HelpDeskWicketApplication`).
**Suggestion:** a core starter (Wicket 11, Spring injection, Spring Modulith, `@WicketTest`, the rules) without
persistence or a UI library, plus add-ons for MongoDB and for Shadwick or Wicket Oat.

### F2 — Objenesis missing at runtime for `@SpringBean` (bug, likely in the starter too)
`@SpringBean` on a bean without a default constructor (any constructor-injected `@Service`) fails at runtime:
`Can't create proxy for …WicketProxy_CategoryService without default constructor - you can remedy this by adding
Objenesis`. All tests passed, because Mockito puts Objenesis on the test classpath only; the running application
answered 500. HelpDesk adds `org.objenesis:objenesis` itself. `dev.jbaby:wicket-spring-boot-starter` 0.3.0 doesn't
declare Objenesis either (only `spring-boot-starter-test`, for its own tests), so a fullstack4j application whose
pages inject a constructor-injected facade probably fails the same way outside its tests (not verified in a
fullstack4j project). Spring's repackaged `org.springframework.objenesis` doesn't count: Wicket looks for
`org.objenesis`.
**Suggestion:** `wicket-spring-boot-starter` brings Objenesis, and a test that starts the application without the
test classpath (or a check for the class) catches it.

### F3 — Wicket application name collides across Spring test contexts (bug)
Wicket registers applications JVM-wide by filter name. A test class with its own Spring context (a `@TestConfiguration`
or `@MockitoBean`) started a second `WicketFilter` named `wicketFilter`, and its Tomcat failed:
`Application with name 'wicketFilter' already exists`. HelpDesk names the filter per Spring context.
**Suggestion:** the starter names the filter (or the application) uniquely per context.

### F4 — BCE as a slice layout (feature)
HelpDesk slices use `boundary`/`control`/`entity` (bce.design) instead of base package + `internal`. It works with
Spring Modulith as it is: `@NamedInterface("boundary")` on `<slice>.boundary` makes `boundary` the slice's only API,
and the base package keeps just the spec (`package-info.java`). `Fullstack4jRules` assumes `internal`.
**Suggestion:** a layout option in `Fullstack4jRules` and in the skill (`layout.md`), with the rule HelpDesk uses
(`ArchUnitTests.bceSlicesKeepTheirLayersAndDirection`): every class in `boundary`, `control` or `entity`, and
dependencies only boundary → control → entity. Notes for the docs:
- Entities and repositories become `public` (control uses them from another package); Spring Modulith hides them.
  A "package-private entities" rule has to exempt `entity` packages.
- `control` returning a record the boundary also exposes creates a package cycle; `control` returns an
  entity-level record (`Category`) and the boundary maps it to its API record (`CategoryDto`).
- Events (staff): `control` publishes the event, so it can't live in `boundary` without breaking the direction.
  `StaffDeactivatedEvent` lives in `entity` (in BCE an event is data) and is exposed on its own with a type-level
  `@NamedInterface("events")`; the rest of `entity` stays hidden. The skill's "events go in the base package" needs
  the BCE counterpart.
- Tests of a listening slice: the ArchUnit "services only from their own module" rule also covers test code, so the
  tickets tests can't drive the staff use case. They publish `StaffDeactivatedEvent` the way staff does (account
  inactive, event, one transaction); staff's own tests prove when it publishes. Worth a recipe in `testing.md`.

- Events leaving the application (tickets): `TicketService` (control) publishes in-process with
  `ApplicationEventPublisher`; a boundary `TicketEventRelay` sends each event to RabbitMQ with
  `@TransactionalEventListener(fallbackExecution = true)`, so a rolled-back change sends nothing. Before, the
  publisher in `control` used the boundary's exchange config, which the direction rule forbids. Worth a recipe next
  to "events first": in-process event in `entity`, relay to a broker in `boundary`.
- Moving records into `entity` changes their fully qualified names, which leak into two strings the compiler can't
  check: a JPQL constructor expression (`select new …AttachmentView(…)`, found when the context failed to start)
  and the JSON converter's trusted packages for RabbitMQ (exact match, not a prefix). A "grep for the old package
  in strings" step belongs in the layout guide's "moving a slice to BCE".

### F5 — Spring Security beside Wicket (improvement)
Wicket forms carry no Spring Security CSRF token, so Spring's CSRF filter rejects them. HelpDesk exempts the Wicket
paths from Spring CSRF and adds Wicket's `ResourceIsolationRequestCycleListener` (Fetch Metadata and Origin checks),
which Wicket 11 does not install by default. The Shadwick user menu signs out through Spring Security's
`POST /logout` with the token (`setSignOutUrl`, `setSignOutFields`).
**Suggestion:** a starter setting or recipe for this pairing (CSRF exemption + resource isolation listener + sign-out).

### F5a — Public pages and error pages with Spring Security (improvement, home and shell)
Once the landing, sign-in and error pages were Wicket pages, three more settings were needed. Visitors who aren't
signed in must be able to load Wicket's packaged CSS, scripts and icons, so `/wicket/resource/**` is public (page
instance URLs under `/wicket/page` stay behind sign-in). The sign-in page keeps Spring's CSRF check: its form posts to
Spring Security's `/login` with the token (`SwLoginForm.setSignInFields`), so `/login` is left out of the CSRF
exemption. And the error pages are Wicket pages that the container reaches with an error dispatch: the Wicket filter
also takes `DispatcherType.ERROR`, an `ErrorPageRegistrar` maps 403, 404 and 500 to them, and `/errors/**` is public,
because Spring Security also authorizes error dispatches. Spring Security's own refusals (`/admin/**` for a
non-administrator) then show the same 403 page as a page's own refusal.
**Suggestion:** the same recipe as F5, with these three; a test that signs in over real HTTP
(`SignInAndErrorPagesTests`) is the only way to see the error dispatch, since MockMvc performs none.

### F6 — Migrating page by page beside Spring MVC (docs)
What made the strangler approach work: `WicketFilter` mapped only to the ported paths (plus `/wicket/*`), with
`WicketFilter.FILTER_MAPPING_PARAM` = `/*` so that mounts stay absolute; mapped to `/*`, Wicket's home page mapper
would take `/` from Spring MVC. The shell links to pages by URL during the migration (see S1).
**Suggestion:** a "migrating an existing Spring MVC application" section in the skill.

### F6a — Access refusals and missing records as HTTP statuses (improvement, tickets)
The use cases throw Spring Security's `AccessDeniedException` (from `@PreAuthorize` or the page's own check) and
the application's `ResourceNotFoundException`. Wicket would answer both with its internal-error page (500).
HelpDesk installs an `IExceptionMapper` (`HelpDeskExceptionMapper`) that walks the cause chain and answers 403 and
404, so a page only loads its data in `onInitialize` and lets the exception through; the earlier pages' own
`AbortWithHttpErrorCodeException` handling is gone. A MockMvc GET is enough to assert the status. Rendered
content, though, needs `WicketTester`: a stateful page answers MockMvc's GET with a redirect to its buffered
render, so the body is empty.
**Suggestion:** the starter registers such a mapper for `AccessDeniedException` (and a documented "not found"
exception), and `testing.md` says when MockMvc is enough (status, resources, stateless pages) and when it isn't.

### F7 — Skill references to update (docs)
- `SKILL.md` and `setup.md` pin Wicket 10.11 and explain the JDK 26+ `@SpringBean` limit with it; check whether it
  still holds with Wicket 11 and update.
- The skill points to `wicket-oat` for the page UI; mention Shadwick.
- `SpecTraceabilityTests` worked unchanged with BCE subpackages and with `@ParameterizedTest` + `@DisplayName("Rn.m — …")`.

### F8 — Restored pages fail under Spring Boot DevTools (bug, likely in the starter too)
With DevTools on (HelpDesk's default for `spring-boot:run`), any request that makes Wicket restore a page from the
page store answered 500: `ClassCastException: cannot assign instance of …WicketProxy_AccessPolicy to field
HelpDeskPage.accessPolicy of type AccessPolicy`. Found with the staff list's Deactivate button; every page is
affected, since the field is in `HelpDeskPage`. Wicket's jars sit in the base class loader, the application's
classes in DevTools' restart class loader. Wicket's `JavaSerializer` resolves classes through `ObjectInputStream`'s
default first (W2), which finds the application's classes in the base class loader as well, while the `@SpringBean`
proxy is rebuilt for the restart class loader's type. A custom `IClassResolver` doesn't help (tried). The fix is
`META-INF/spring-devtools.properties` with `restart.include` for the Wicket and Shadwick jars, so that Wicket loads
where the application does; a DevTools restart still works. No test catches it: `WicketTester` keeps pages in memory
and tests run without DevTools.
**Suggestion:** `wicket-spring-boot-starter` ships that `spring-devtools.properties` (with a pattern libraries like
Shadwick and Wicket Oat can extend, or one entry each), and the setup docs mention it.

### F9 — Page shape in `layout.md` (docs)
HelpDesk's pages follow the structure of `wicket-forms-example`: `onInitialize` is the page's outline, one
expression that mirrors the markup (`add(card(form(name(), email(), mobile(), cancel(), save())))`), with one factory
method per component named after its `wicket:id` and containers taking their children as arguments. Two refinements
over the example: every factory returns its component (no `void` builders adding to fields), and models are attached
to the components that use them, so pages need no `onDetach` (an `onDetach` touching a model created in an aborted
`onInitialize` threw a `NullPointerException` after a 404). The convention is in HelpDesk's `AGENTS.md`.
**Suggestion:** show this shape in the skill's page example (`layout.md`), so generated pages start readable.

### F10 — `facadeMethodsHaveACaller` misses overrides of generic interfaces (bug)
A boundary's `@Component` that implements `Customizer<HttpSecurity>` fails the rule (0.8.1): "`customize(HttpSecurity)`
is a public method of the facade … that nothing calls". `Fullstack4jRules.overrides` looks the method up in the interface
by its exact parameter types, but there the parameter is erased to `Object`. HelpDesk declares the customizer as a
`@Bean` instead (`users/boundary/SignOutDeactivatedConfig`).
**Suggestion:** also treat a method as an override when the class has a bridge method of the same name and number of
parameters, which the compiler adds in exactly this case.

## Shadwick

**Status (2027-01-01):** HelpDesk is on Shadwick 0.4.1, at first ahead of the 0.4.0 that fullstack4j 0.8.1 pinned. Its look is now
Shadwick's `siva` skin, so the `siva` theme keeps only the rule for HelpDesk's own logo, and the pages load nothing from
Google Fonts. The New Ticket page saves with `SwSubmitButton`, which ignores a second click.

**Status (2026-12-15):** Shadwick 0.4.0 (released 2026-12-14, items B1–D3 of its roadmap) closes S1, S3, S5, S6,
S8, S10, S11, S13 and S15, renames the data table's `clear` link (S7) and documents S9; S2 became its Spring Boot
guide. Each entry below says what replaced its workaround. HelpDesk is on 0.4.0 and its workarounds are gone: `ShadwickTexts` and its loader (the wording is in
`HelpDeskWicketApplication.properties`), `NavigationTarget` and the `newMenuLink` override (HelpDesk keeps
`isCurrentPage` so a page below an entry, such as a ticket, marks it), the `newInput` override in `Fields.select`
(`setPlaceholder`), the rule removal in `Fields.email`/`newPassword` (`setAddressValidation(false)`,
`setRequired(false)`), `AnalyticsPage` writing `days=30` (`setDefault`), the inner input's `Required` in
`AssistantPage` (`setRequired(true)`, worded by `SwMessageInput.required`), the source badges (`MessageSource.of`)
and the scoped `clear` locator in `TicketsPageTests`. `FieldErrors` stays: Shadwick shows it as a recipe, not an API.
Moving found S16, which the 0.4.0 changelog still leaves out.

### S1 — Sidebar entries for URLs (feature)
`MenuItem` and `SwSidebar` only take page classes. HelpDesk's sidebar must also link to Spring MVC pages during
the migration, and the shell module must not depend on other slices' page classes (it would create a cycle). The
workaround: every entry names a never-instantiated marker page with the path as a parameter, and `HelpDeskPage`
overrides `newMenuLink` (an `ExternalLink`) and `isCurrentPage` (`shell/boundary/NavigationTarget.java`).
**Suggestion:** `MenuItem.of(label, String url)` (or an `IModel<String>` href), with current-page matching by path.
The same would help `SwUserMenu.addLink`.
**Fixed in 0.4.0:** `MenuItem.of(label, url)` and `SwUserMenu.addLink(label, url)`. `HelpDeskPage` builds its
entries with them; `NavigationTarget` and the `newMenuLink` override are gone. `isCurrentPage` stays, because
Shadwick matches the exact path and a page below an entry (a ticket under All Tickets) should mark it too.

### S2 — Spring Boot recipe (docs)
The installation guide says a Wicket filter setup is needed but shows none. A Spring Boot recipe would have saved
the most time: `FilterRegistrationBean<WicketFilter>`, `SpringComponentInjector`, Objenesis (F2), unique filter name
(F3), Spring Security (F5), DevTools (F8: Shadwick's own jar must be in the restart class loader too).
**Where it belongs:** with the fullstack4j starter (F1) rather than in Shadwick's docs, because that is where this
setup lives; the starter's DevTools settings should cover Shadwick's jar too.
**0.4.0:** Shadwick added a Spring Boot guide covering all of it. The starter side (F1, F2, F3, F8) is still open.

### S3 — Themes with web fonts and the CSP (docs)
The HelpDesk themes (`static/css/themes/*.css`, shadcn tokens) dropped in unchanged as Shadwick themes via a
context-relative `UrlResourceReference`. They `@import` Google Fonts, which Wicket's default CSP blocks; HelpDesk
adds `fonts.googleapis.com` to `style-src` and `fonts.gstatic.com` to `font-src`. The theming guide mentions the CSP
for fonts but could show these two lines. "Unchanged" held for the tokens only; the themes' own rules did not carry
over (S15).
**Fixed in 0.4.0:** the theming guide shows the two CSP lines.

### S4 — Withdrawn
This entry reported `https://shadwick.dev/` as unreachable. Shadwick hadn't published that address yet: it was a guess
made during the migration, and the documentation lived at https://danielbartl.github.io/shadwick/. Since 2026-12-15
Shadwick serves its documentation at https://shadwick.dev/, and the old addresses redirect there. The number is kept
so that S5–S15 keep theirs.

### S5 — Field components bring rules the use case already has (improvement, residents)
The residents slice keeps its rules once, as Bean Validation on `CreateResidentCmd`, and the page shows the
service's `ConstraintViolationException` next to the fields (`shell/boundary/FieldErrors.java`). Two Shadwick
fields add their own Wicket validation: `SwEmailField` (Wicket's `EmailTextField` adds `EmailAddressValidator`) and
`SwPasswordField` (`PasswordTextField` is required by default). A Wicket validation error stops the submit before
`onSubmit`, so with an invalid email the page showed only that error, and the short password and invalid mobile
were reported one submit later; Spring MVC showed all of them at once. HelpDesk removes both rules from the inputs
(`shell/boundary/Fields.java`, `email()` / `newPassword()`, used by the add-resident and staff forms).
**Suggestion:** a documented way to keep a field's input type without its built-in rule (e.g.
`SwEmailField.withoutValidator()` or a constructor flag), and a small helper like `FieldErrors`: put a
`ConstraintViolationException` on the fields whose ids match the property names, or Bean Validation support via
`wicket-bean-validation` in a recipe.
**Fixed in 0.4.0:** `SwEmailField.setAddressValidation(false)`, and the inputs guide shows how to put a use case's
violations on the fields. `Fields` uses it, and `setRequired(false)` on the password field; `FieldErrors` stays.

Worked well and needs nothing: field labels feed Wicket's `${label}` messages ("Name is required"),
`SwFeedbackPanel` shows session messages after a redirect, `SwFormErrors`, `SwEmptyState`, `SwBadge`, the sign-out
with Spring Security. For residents also `SwTelField`, `SwTextArea` with a description, `setPlaceholder`, and
`addToInput` for `autocomplete`. For staff `SwMultiCombobox<Long>` with `setChoiceId`/`setDisplay`: the edit form
offers the active categories plus the inactive ones already handled, labelled "(inactive)", and an id outside the
offered choices is rejected before the use case runs.

### S6 — Text of the empty option in a select (feature, tickets)
`SwDropdownChoice` offers no way to set the text of its null option ("All statuses", "Choose a category"), which
every filter and form select needed; Wicket's default is "Choose One". HelpDesk's `Fields.select` overrides the
protected `newInput` to return a `DropDownChoice` that overrides `getNullValidDisplayValue()` and
`getNullKeyDisplayValue()`.
**Suggestion:** `SwDropdownChoice.setPrompt(String)` (or `setNullOption(IModel<String>)`), used for both the
"null valid" and the "nothing chosen yet" option.
**Fixed in 0.4.0:** `SwDropdownChoice.setPlaceholder(...)` is now the empty option's text. `Fields.select` uses it,
and the `newInput` override is gone.

### S7 — Data table, attachments and dropzone (worked well, tickets)
`SwDataTable` with `TableQuery` gave bookmarkable paging and sorting (`?page=1&sort=title,asc`), and
`TableQuery.forSearch(...)` let the filter form redirect to the first page with the filters as parameters, which
keeps the home page's shortcuts (`/tickets?assignee=none`) working. `SwBadgeColumn`, `SwDateColumn` (pattern and
zone) and `SwLinkColumn.toPage` covered every column. `SwLinkFilter` with counts replaced the status tabs.
`SwFileDropzone` (accept, count and size limits, previews) and `SwAttachmentGroup`/`SwAttachment` for the gallery
needed nothing extra. One surprise: the data table always holds an invisible `bulkActions:clear` link, so a
page's own `clear` link needs `.inside(...)` in testkit locators (testkit's message said exactly that). Since 0.4.0
the table's link is `clearSelection`, so `TicketsPageTests` locates `clear` without `.inside(...)`.

### S8 — A link filter whose default is not its first value (feature, analytics)
The analytics page offers the last 7, 30 or 90 days and shows 30 when the address names none. `SwLinkFilter` takes a
missing or unknown parameter for its first value, so it marked "Last 7 days" while the page showed 30. Putting 30
first would scramble the order. HelpDesk writes the default into the page's own parameters in `onInitialize`
(`getPageParameters().set("days", 30)`) before the filter reads them.
**Suggestion:** `SwLinkFilter.setDefault(T)` (or `setDefaultValue`), the value chosen for a missing or unknown
parameter, which its link would then also leave out of the address.
**Fixed in 0.4.0:** `SwLinkFilter.setDefault(value)`. `AnalyticsPage` uses it and no longer writes `days=30`.

### S9 — Charts and stat cards (worked well, analytics)
`SwChart` replaced every Shadleaf chart with no gaps: grouped bars per day with `CategoryFormat.DATE` for the
tooltip and data table and `setAxisCategoryFormat(DAY)` for the axis, one-series bars with `setShowLegend(false)` and
`setColor(n)`, and `ValueFormat.INTEGER`. Its "View data" table is a real `<table>`, which made the charts testable
and accessible for free. `SwStatCard` took both numbers and preformatted text ("2 / 1", "3h 0m") and
`setHeadingLevel(2)`. Two things to know: a chart draws its own title as a `<figcaption>`, so a card around it needs
no header of its own (the Shadleaf page had both); and the stat cards carry `sw-card`, so a theme rule written for
Shadleaf's `.card` had to change.

### S10 — A message box that says why it refused a message (feature, assistant)
The assistant's old form answered a blank question with "Type a question" and a long one with "Questions must be at
most 2000 characters". `SwMessageInput` drops a blank message without a word, so `onSend` never sees it. And if
`onSend` refused a message, by putting an error on the box, the box would still be emptied: `sendMessage` clears the
text whatever `onSend` did, so the user would lose what they typed. HelpDesk makes the box required
(`getBox().getInput().setRequired(true)`), uses `setMaxLength(2000)` and words both rules in
`AssistantPage.properties` (`Required`, `StringValidator.maximum`). The use case checks the same rules
(`AssistantService.ask`, Bean Validation), so R1.5 holds for any caller; the page repeats them only so that a
refused question stays in the box.
**Suggestion:** `setRequired(boolean)` with its own message resource, and keep the text when `onSend` left an error
on the box (or offer a `reject(String)` for it), so a use case can refuse a message.
**Fixed in 0.4.0:** `SwMessageInput.setRequired(true)`, worded by `SwMessageInput.required`, and `reject(reason)`.
`AssistantPage` uses `setRequired(true)` with its own wording (see S16) and keeps `setMaxLength(2000)`.

### S11 — Sources without a link (feature, assistant)
`SwMessageList.setSources` takes `MessageSource(label, url)` and requires the URL. The assistant's sources are
knowledge base sections ("Amenities - Swimming pool") with no page of their own, so HelpDesk shows them as outline
badges in the actions slot, beside the ticket drafts, instead.
**Suggestion:** `MessageSource.of(label)` for a source shown as text; the list already renders a source without an
`href` as its label.
**Fixed in 0.4.0:** `MessageSource.of(label)`, shown as text. `AssistantPage` passes the sources to
`SwMessageList.setSources`, and the badges are gone.

### S12 — Answers written in the background (worked well, assistant)
`SwMessageList.setPending` with `SwMessageInput.setUpdates` replaced the htmx spinner (`hx-trigger="load"` on a
fragment that asked for the answer) with no script of HelpDesk's own: the question shows at once, the pending turn
polls, and the list shows the answer when the pending model turns false, also after the page is opened again. The
application's part was small: the use case runs the model on Spring's `applicationTaskExecutor`, wrapped in
`DelegatingSecurityContextRunnable` so that the model's tools run as the signed-in user, and the questions waiting
for an answer are transient in the session-held conversation, so a stored and restored session doesn't wait forever.
Tests wait with Awaitility and then run `tester.executeAllTimerBehaviors(page)`. One difference: without
JavaScript, the old page answered before redirecting; now the pending turn's no-script link ("Load content") checks
again. The spec states this as R2.5.
**Suggestion (fullstack4j):** a recipe for background work in `layout.md` and `testing.md`: where the executor
goes, passing the security context on, and how a test waits for the result.

### S13 — Error pages, and texts an application can't override (bug, shell)
`SwAccessDeniedPage`, `SwNotFoundPage` and `SwInternalErrorPage` replaced HelpDesk's three Thymeleaf error pages,
mounted at `/errors/403`, `/404` and `/500` with the container's error mapping, as the error pages guide shows. They
look a little different: they have no site header, which the guide explains (they still render when the layout is
what fails). The guide says to override the `SwErrorPage.*` texts "in your application's properties", but that has
no effect: Wicket's `ComponentStringResourceLoader`, which reads the component's own `.properties` (Shadwick's), comes
before the application's `ClassStringResourceLoader`, so Shadwick's texts always win. The same holds for
`SwLoginForm.failed`. HelpDesk adds a `ClassStringResourceLoader` for a class of its own (`ShadwickTexts`) at the
front of the string resource loaders, and words the texts there.
**Suggestion:** a working way to override the texts (`ShadwickSettings.setTexts(Class)` adding such a loader, or
reading application resources first), and a test that an override in the application's properties takes effect.
**Fixed in 0.4.0:** the application's properties now word Shadwick's texts (`ShadwickSettings.setTexts(Class)` names
another class). HelpDesk words them in `HelpDeskWicketApplication.properties`; `ShadwickTexts` and its loader are
gone. Since HelpDesk words them only in English, they now replace Shadwick's translations in every language.

### S14 — The sign-in form with Spring Security (worked well, shell)
`SwLoginForm.setSignInUrl("/login")` with `setSignInFields` (the CSRF token) and `setFailed(?error)` replaced the
Thymeleaf form with no gaps, Spring Security still checking the credentials. `SwSiteHeader` and `SwModeToggle`
made the public layout, the light and dark mode included, which the Thymeleaf pages had through Shadleaf.

### S15 — Shadleaf themes and skins don't carry over, and nothing says so (docs, cleanup)
The HelpDesk themes add a few rules of their own on Shadleaf's component classes (`.button`, `.badge`, `.card`,
`.sidebar-menu-button[aria-current='page']`, `.table thead th`, `.toast`, ...). Shadwick prefixes the same classes
with `sw-` (`.sw-button`, `.sw-badge`, ...), so from the first ported page on those rules matched nothing: the siva
theme lost its ink outlines and hard shadows, and aurora its gradient buttons, without any error. The attributes the
rules select on are the same (`data-variant`, absent for the default variant; `aria-current`), and Shadwick keeps its
own rules in cascade layers, so renaming the classes was the whole fix. Likewise the `shadleaf.skin` property
(`SHADLEAF_SKIN`) was silently ignored: Shadwick takes its skin from `ShadwickSettings.setSkin(Skin)`. HelpDesk now
reads `app.skin` (`APP_SKIN`, default `vega`, since 0.4.1 `siva`) and passes it on.
**Suggestion:** a "Coming from Shadleaf" page: the `sw-` prefix on every class (unchanged attributes and tokens), the
skin setting, and that a theme's tokens carry over as they are.
**Fixed in 0.4.0:** the "Coming from Shadleaf" guide.

### S16 — 0.4.0's message box ignores the 0.3.0 workaround's wording (changelog, assistant)
0.4.0 words a blank message in `SwMessageInput` with its own key, `SwMessageInput.required`, even when the
application made the inner input required itself, the 0.3.0 workaround. HelpDesk's `Required=Type a question` was
then silently replaced by "Write a message first." (caught by `AssistantPageTests`, R1.5). The changelog lists this
under neither Changed nor the removable workarounds.

**Suggestion:** a line under Changed: an application that made `getBox().getInput()` required words the message
with `SwMessageInput.required` now, or calls `setRequired(true)`. Still missing from the released 0.4.0 changelog.

### S17 — Axis labels repeat when a chart's numbers are small (bug, analytics)
With `ValueFormat.INTEGER` and a highest value of 2, the axis of "Created vs. resolved" reads 0, 0, 1, 2, 2: its ticks
are 0, 0.5, 1, 1.5 and 2, and the format rounds them. Found in 0.4.1 in the system document's screenshots.

**Suggestion:** ticks at least 1 apart when the axis shows whole numbers.

## wicket-testkit

**Status (2026-12-17):** wicket-testkit 0.5.0 closes T1–T6: `sameOrigin()`, `assertStatus`, `texts`, `assertText`
and `assertNoText`, `FormHelper.attach`, the starter's test coordinates in the guide, and the typed lookup by label
in `byLabel`'s Javadoc. HelpDesk uses them; `BrowserLikeWicketTester` is gone.

### T1 — Form submits refused by Wicket's resource isolation (feature)
With `ResourceIsolationRequestCycleListener` installed (F5), every form submit from `WicketTester` gets 403: tester
requests carry no `Sec-Fetch-Site` or `Origin` header, which the listener treats as unknown and aborts.
HelpDesk's workaround is a tester subclass that adds `sec-fetch-site: same-origin` to every request
(`src/test/java/dev/sivalabs/helpdesk/BrowserLikeWicketTester.java`, overriding `processRequest`).
**Suggestion:** an option for browser-like requests, e.g. `WicketTestkit.of(tester).sameOrigin()`.

### T2 — HTTP status assertions (feature)
Asserting a 404 page needed `tester.getLastResponse().getStatus()`.
**Suggestion:** `assertStatus(404)` / `assertNotFound()`.
Since the tickets port, pages let `ResourceNotFoundException` reach the application's exception mapper (F6a).
`WicketTester` re-throws a page's exceptions by default, so a "not found" test calls
`tester.setExposeExceptions(false)` to get the 404 a browser gets; a tester option for this would sit well beside
T1's browser-like requests.

### T3 — Read a column of a repeater (feature)
To check that a list contains a name without spelling out the whole table, HelpDesk maps
`kit.all(locate(Label.class).withId("name"))` to model strings (`CategoriesPageTests.listedNames`).
**Suggestion:** `kit.texts(locator)` or `assertColumn(repeater, "name").contains(…)`.

### T4 — Spring Boot integration in the guide (docs)
The guide refers to `@WicketTest` from "the dev.jbaby Wicket Spring Boot starter's test module" without its
coordinates.

Worked well: `byLabel` finds Shadwick fields by their label, `inRowOf` finds a row's form by its record,
`assertRows` reads Shadwick badges, `assertFeedbackOn` and `assertSuccess` (session message after a redirect).

### T5 — Typed lookup by label (docs, staff)
`page.one(byLabel("Categories"))` is typed `FormComponent<?>`, so reading a `ListMultipleChoice`'s choices needs a
cast. Corrected on 2026-12-15: testkit already offers the typed lookup. `byLabel(text)` is short for
`locate(FormComponent.class).withLabel(text)`, and `page.one(locate(ListMultipleChoice.class).withLabel("Categories"))`
returns a `ListMultipleChoice` (tried in `StaffPageTests`, which passed). Only the unchecked step to
`ListMultipleChoice<Long>` remains, which comes from the erased class literal and no API can remove.
**Suggestion:** `byLabel`'s Javadoc and the guide point to `locate(Type.class).withLabel(text)` for a typed field.
`chooseMultiple` and `inRowOf(model object)` worked well for the category picker and the per-row Deactivate/Activate
forms.

### T6 — Literal text assertions and file uploads (feature, tickets)
`tester.assertContains` takes a regular expression, so `assertContains("Plumbing (inactive)")` fails on a page
that shows exactly that text; HelpDesk asserts on `getLastResponseAsString()` instead. Attaching a file needs
`form.formTester().setFile("images:input", new org.apache.wicket.util.file.File(...), "image/png")`, which means
knowing Shadwick's inner `input` id and Wicket's own `File` type.
**Suggestion:** `assertText(String)` matching literally, and `FormHelper.attach(byLabel("Images"), Path,
contentType)`.

## Upstream: Apache Wicket

### W1 — `MockHttpServletRequest` header names are case-sensitive (bug)
`MockHttpServletRequest.getHeader` looks names up in a case-sensitive `ValueMap`, unlike a servlet container. A test
that sets `Sec-Fetch-Site` is not seen by `FetchMetadataResourceIsolationPolicy`, which reads `sec-fetch-site`.
HelpDesk sets the header in lower case.

### W2 — `JavaSerializer` resolves classes before asking the application's class resolver (improvement)
`JavaSerializer.ClassResolverObjectInputStream.resolveClass` calls `ObjectInputStream.resolveClass` (the latest
user-defined loader, i.e. Wicket's own) first and the application's `IClassResolver` only on
`ClassNotFoundException`, while `LazyInitProxyFactory.ProxyReplacement` uses the `IClassResolver` directly. When a
class is visible in both loaders, a restored page mixes them (F8). Asking the `IClassResolver` first would make the
setting authoritative.

## HelpDesk: temporary state to clean up

- The analytics requirements cover `TicketStatistics`, which is in `tickets.control` because it reads the ticket
  repository; its tests live with the analytics component (`AnalyticsTests`).
- RabbitMQ: the ticket events moved to `tickets.entity`, so their JSON type ids changed and the converter now
  trusts `dev.sivalabs.helpdesk.tickets.entity`. Messages still in the durable notifications queue from before the
  deploy can't be read and go to the dead-letter queue: drain the queue before deploying, or accept losing those
  emails.
