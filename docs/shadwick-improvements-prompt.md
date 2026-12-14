# Prompt: Shadwick improvements from the HelpDesk port

Paste everything below the line into a session in `~/Projects/shadwick`.

---

HelpDesk (`/home/db/Projects/HelpDesk`, branch `spike/wicket-categories`) is now fully ported from Thymeleaf +
Shadleaf to Wicket 11 + Shadwick 0.3.0. The port found the gaps listed below. Each one has a working workaround in
HelpDesk, which shows the need and gives a test case. The full findings are in
`/home/db/Projects/HelpDesk/docs/migration-report.md` (section "Shadwick", items S1–S15). Read it, and read the
HelpDesk files named below, before you change anything.

I checked every item below against Shadwick `main` (0.4.0-SNAPSHOT, 05f5d13) on 2026-12-13. Each one still applies.

## How to work

1. Follow `CLAUDE.md` and the rules `ROADMAP.md` keeps for new items. First, propose these as 0.4.0 roadmap items:
   order, size, and whether each is needed or optional. Show me that proposal before you write any code.
2. Then take one item at a time. For each item:
   - Write a test first that fails for the reason HelpDesk ran into.
   - Then change the API.
   - Update the component's docs page under `docs/components/` and the `CHANGELOG.md`.
   - Run the full build.
3. Keep the APIs consistent with Shadwick's existing fluent setters and `IModel` overloads.
   - A new API is additive: no breaking change to 0.3.0 users.
   - Give new texts a resource key with a default value, like existing components do.
4. Don't commit or push unless I ask. Pushing `main` publishes the website and redeploys Railway.
5. When an item is done, note which HelpDesk workaround it makes removable. Don't change HelpDesk from this session.

## Bugs

### B1 — Applications can't override Shadwick's texts (report S13)

**Problem**
- `docs/components/error-pages.md` (around line 37) tells applications to override the `SwErrorPage.*` texts in
  their own properties. That has no effect:
  - Wicket's `ComponentStringResourceLoader` reads the component's own `.properties` (Shadwick's).
  - It runs before the application's `ClassStringResourceLoader`, so Shadwick's text always wins.
- `SwLoginForm.failed` has the same problem, as does probably every Shadwick text.

**HelpDesk workaround**
- `src/main/java/dev/sivalabs/helpdesk/HelpDeskWicketApplication.java` (around line 111) adds a
  `ClassStringResourceLoader(ShadwickTexts.class)` at the front of the string resource loaders.
- The wording is in `src/main/resources/dev/sivalabs/helpdesk/ShadwickTexts.properties`.

**Wanted**
- A working, documented way to override texts. For example, `ShadwickSettings.setTexts(Class<?>)` could install such
  a loader, or the application's resources could be read first.
- A test proving that an override in the application's properties takes effect, for an error page and for the login
  form.
- Fix the docs claim.

## Component features

### C1 — Sidebar and user-menu entries that link to a URL (S1)

**Problem**
- `MenuItem.of(...)` only takes a `Class<? extends Page>`, and `SwUserMenu.addLink` takes only a page class too.
- An application migrating page by page has to link to non-Wicket pages.
- A shell module must not depend on other modules' page classes, because that creates cycles.

**HelpDesk workaround**
- `shell/boundary/NavigationTarget.java`: a marker page that is never instantiated, with the path as a parameter.
- `shell/boundary/HelpDeskPage.java` overrides `newMenuLink` (it returns an `ExternalLink`) and `isCurrentPage`.

**Wanted**
- `MenuItem.of(label, String url)` and an `IModel<String>` overload.
- Current-page matching by path, with `aria-current="page"` set as for page items.
- The same for `SwUserMenu.addLink`.

### C2 — Text of a select's empty option (S6)

**Problem**
- `SwDropdownChoice` (`components/form/SwDropdownChoice.java`) can't set the text of its null option. Wicket's
  default is "Choose One".
- Every filter and form select in HelpDesk needed its own text: "All statuses", "Choose a category".

**HelpDesk workaround:** `shell/boundary/Fields.java` (around line 66) overrides `newInput` to return a
`DropDownChoice` that overrides `getNullValidDisplayValue()` and `getNullKeyDisplayValue()`.

**Wanted:** `setPrompt(String)` and `setPrompt(IModel<String>)`, used for both the "null valid" option and the
"nothing chosen yet" option.

### C3 — A link filter's default value (S8)

**Problem**
- `SwLinkFilter` takes a missing or unknown parameter for its first value (around line 187).
- HelpDesk's analytics offers 7, 30 and 90 days and shows 30 by default, so the filter marked "Last 7 days" while the
  page showed 30.

**HelpDesk workaround:** `analytics/boundary/AnalyticsPage.java` (around line 73) writes the default into the page
parameters before the filter reads them.

**Wanted**
- `setDefault(T)`: the value chosen for a missing or unknown parameter.
- That value's link leaves the parameter out of the address.

### C4 — A message box that can refuse a message (S10)

**Problem**
- `SwMessageInput` drops a blank message without a word.
- `sendMessage()` (around line 112) clears the text whatever `onSend` did. When `onSend` refuses a message by putting
  an error on the box, the user loses what they typed.

**HelpDesk workaround:** `assistant/boundary/AssistantPage.java` (around lines 200–206):
- `getBox().getInput().setRequired(true)` and `setMaxLength(...)`.
- Both messages are worded in `AssistantPage.properties`.

**Wanted**
- `setRequired(boolean)` with its own message resource.
- Keep the text when `onSend` left an error on the box, or add `reject(String)` for it.

### C5 — Message sources without a link (S11)

**Problem**
- The `MessageSource(label, url)` record (`components/MessageSource.java`) requires the URL.
- HelpDesk's assistant cites knowledge-base sections that have no page of their own. HelpDesk shows them as badges
  instead (`AssistantPage.java`, `sources(...)`).

**Wanted**
- `MessageSource.of(label)` with a null URL.
- Check that `SwMessageList` renders a source without an `href` as its label.

### C6 — Fields without their built-in validation rule (S5)

**Problem**
- `SwEmailField` (an `EmailTextField`, so it has an `EmailAddressValidator`) and `SwPasswordField` (a
  `PasswordTextField`, required by default) bring their own validation rules.
- When the use case already validates with Bean Validation, a Wicket validation error stops the submit before
  `onSubmit`. The user then sees one error per submit instead of all of them at once.

**HelpDesk workaround**
- `shell/boundary/Fields.java` (around lines 31–44) removes the validator and calls `setRequired(false)`.
- `shell/boundary/FieldErrors.java` puts a `ConstraintViolationException` on the fields whose ids match the property
  names.

**Wanted**
- A documented way to keep the input type without the built-in rule: `withoutValidation()`, or a constructor flag.
- Optional: a recipe or helper for showing a use case's Bean Validation violations next to the fields.

## Documentation

### D1 — "Coming from Shadleaf" guide (S15, S3)

**Problem:** this is the most costly gap, because nothing fails. HelpDesk's themes had rules on Shadleaf classes
(`.button`, `.badge`, `.card`, `.sidebar-menu-button[aria-current='page']`, `.table thead th`, `.toast`). Those rules
silently matched nothing under Shadwick's `sw-` classes. The `shadleaf.skin` property was silently ignored too.

**Wanted:** a guide next to `docs/guides/coming-from-shadcn.md` that covers:
- The `sw-` prefix on every class, and that the attributes (`data-variant`, absent for the default variant, and
  `aria-current`) and the tokens are unchanged.
- That Shadwick's rules sit in cascade layers, so unlayered theme rules win.
- That the skin comes from `ShadwickSettings.setSkin(Skin)`.
- That a theme's tokens carry over as they are.
- Optionally, a short class-mapping table.

**Before and after:** compare `git -C /home/db/Projects/HelpDesk show 6088b5a -- src/main/resources/static/css/themes`.

**Also add:** in `docs/guides/theming.md` "Fonts and radius" (around line 99), the two CSP lines a theme that imports
Google Fonts needs:
- `fonts.googleapis.com` in `style-src`
- `fonts.gstatic.com` in `font-src`

### D2 — Smaller notes (S7, S9)

- `SwDataTable` always holds an invisible `bulkActions:clear` link. A page's own `clear` link then needs a scoped
  locator in tests. Mention this in the data table page, or rename the internal id.
- `SwChart` draws its own title as a `<figcaption>`, so a card around it needs no header. Stat cards carry `sw-card`.
  Mention both on the chart and stat card pages.

## Out of scope

- Wicket upstream (report W1, W2), wicket-testkit (T1–T6) and fullstack4j (F1–F9) have their own projects.
- The Spring Boot setup recipe (report S2) goes to the fullstack4j starter work with F1, F2, F3, F5, F5a and F8, not
  to Shadwick.
- The report's S4 is withdrawn: it named an address Shadwick never published. There is nothing to do for it.
