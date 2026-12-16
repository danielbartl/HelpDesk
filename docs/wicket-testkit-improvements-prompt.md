# Prompt: wicket-testkit improvements from the HelpDesk port

Paste everything below the line into a session in `~/Projects/wicket-testkit`.

---

HelpDesk (`/home/db/Projects/HelpDesk`, branch `spike/wicket-categories`) is fully ported from Thymeleaf +
Shadleaf to Wicket 11 + Shadwick, and its page tests use wicket-testkit 0.4.0 with a `WicketTester` running in the
Spring context. The port found the gaps listed below. Each one has a working workaround in HelpDesk, which shows the
need and gives a test case. The full findings are in `/home/db/Projects/HelpDesk/docs/migration-report.md`
(section "wicket-testkit", items T1–T6). Read it, and read the HelpDesk files named below, before you change anything.

I checked every item below against wicket-testkit `main` (0.4.1-SNAPSHOT, `d320afa`) on 2026-12-15. None of them is
in 0.4.0.

## How to work

1. The spec in `src/main/java/dev/jbaby/wicket/testkit/package-info.java` is the source of truth, and
   `SpecTraceabilityTests` ties every requirement id to a test. First propose the changes as spec changes: the new
   operations, the new requirement ids (R10 onwards, or new ids in an existing group; never renumber or reuse one),
   and their order and size. Show me that proposal before you write any code.
2. Two items (I3, I5) contradict the spec's "Out of scope" list. Don't move anything out of that list yourself:
   say what would change and let me decide.
3. Then take one item at a time. For each item:
   - Write the test named by its requirement id first, and check that it fails for the reason HelpDesk ran into.
   - Then change the API.
   - Update the README, `site/guide.html` and the release notes for the next version under `docs/releases/`.
   - Run the full build.
4. Keep the APIs consistent with the existing ones: locators for what to act on, `one`/`all`/`exists` for lookups,
   failure messages in the style of R7. A new API is additive: no breaking change to 0.4.0 users.
5. Don't commit or push unless I ask. When an item is done, note which HelpDesk workaround it makes removable.
   Don't change HelpDesk from this session.

## Items

### I1 — Requests that look like a browser's (report T1, needed)

**Problem**
- An application that installs Wicket's `ResourceIsolationRequestCycleListener` (Fetch Metadata and Origin checks),
  as HelpDesk does beside Spring Security, gets a 403 for every form submit from `WicketTester`: tester requests
  carry neither `Sec-Fetch-Site` nor `Origin`, which the listener treats as unknown and refuses.
- HelpDesk's workaround is a tester subclass that sets `sec-fetch-site: same-origin` on every request:
  `/home/db/Projects/HelpDesk/src/test/java/dev/sivalabs/helpdesk/BrowserLikeWicketTester.java`, overriding
  `processRequest`.
- The name must be lower case: `MockHttpServletRequest.getHeader` matches header names case-sensitively, unlike a
  servlet container, and `FetchMetadataResourceIsolationPolicy` reads `sec-fetch-site` (report W1, a Wicket bug).

**Wanted:** an option on the kit, such as `WicketTestkit.of(tester).sameOrigin()`, after which every request the
tester sends looks like one from the application's own pages.
- Setting the header only in the kit's own `click` and `submit` isn't enough: `tester.startPage`, redirects and the
  tester's own calls bypass the kit.
- A likely way: register a request cycle listener on the tester's application that sets the header on the mock
  request in `onBeginRequest`. The resource isolation listener checks later, in `onRequestHandlerResolved`. Verify
  this with a test application that installs `ResourceIsolationRequestCycleListener`.
- Decide and document whether the option can be turned off again, and what it does to a tester shared between
  tests.

### I2 — The status the application answers with (report T2, needed)

**Problem**
- HelpDesk's pages let a use case's "not found" exception reach the application's `IExceptionMapper`, which answers
  404. `WicketTester` rethrows a page's exceptions by default, so a "not found" test first calls
  `tester.setExposeExceptions(false)` and then reads `tester.getLastResponse().getStatus()`:
  `/home/db/Projects/HelpDesk/src/test/java/dev/sivalabs/helpdesk/categories/CategoriesPageTests.java` (around line
  137) and `staff/StaffPageTests.java` (around line 227).

**Wanted**
- `kit.assertStatus(int)`, perhaps with `assertNotFound()` and `assertForbidden()`, with a failure message that
  names the status the response had.
- A documented way to get the answer a browser gets, through the application's exception mapper: a kit option
  beside I1, or a note that `setExposeExceptions(false)` goes with `assertStatus`. Propose which.
- Check this against the spec's "a method for every WicketTester method" line in "Out of scope": say why a status
  assertion belongs in the kit, or drop it.

### I3 — Literal text on the page (report T6, needs your decision on scope)

**Problem**
- `tester.assertContains` takes a regular expression, so `assertContains("Plumbing (inactive)")` fails on a page
  that shows exactly that text. HelpDesk asserts on `tester.getLastResponseAsString()` instead, about ten times
  (`tickets/TicketsPageTests.java` around line 358, `analytics/AnalyticsPageTests.java`, `shell/ShellPageTests.java`).
- `analytics/AnalyticsPageTests.java` (around line 193) has its own `text(html)`, which drops scripts and tags and
  collapses whitespace, so that a test can assert what a reader sees.

**Wanted:** `kit.assertText(String)` and `kit.assertNoText(String)`, matching literally against the page's visible
text (scripts and tags removed, whitespace collapsed, character references decoded), with a failure message that
shows a short excerpt of that text.

**Scope:** the spec lists "markup or HTML assertions beyond WicketTester's own" as out of scope. Propose either
moving this into scope (a text assertion, not a markup one) or dropping it.

### I4 — The texts of one column (report T3, optional)

**Problem:** to check that a list contains a name without spelling out the whole table, HelpDesk maps labels to
strings: `listedNames()` in `categories/CategoriesPageTests.java` (around line 187) and the same in
`staff/StaffPageTests.java`:
`page.all(locate(Label.class).withId("name")).stream().map(Label::getDefaultModelObjectAsString).toList()`.

**Wanted:** `kit.texts(locator)`, returning the shown text of every match in page order, next to `one`, `all` and
`exists`. Decide what "shown text" means for a component that isn't a `Label` (its default model as a string, as
`assertLabel` does, or its rendered text). This fits U7 in `wicket-testkit-api-usability-ideas.md`.

### I5 — Attaching a file (report T6, needs your decision on scope)

**Problem**
- Attaching a file needs `form.formTester().setFile("images:input", new org.apache.wicket.util.file.File(path.toFile()), "image/png")`
  (`tickets/TicketsPageTests.java`, around line 209). The test must know the inner id of Shadwick's file dropzone
  (`input`) and use Wicket's own `File` type, while every other field is found by its label.

**Wanted:** `FormHelper.attach(locator, Path... files)` (with a content type per file, or one guessed from the
name): it finds the `FileUploadField` that is, or is inside, the located component, works out its path relative to
the form, and hands the files to `FormTester.setFile` / `setFiles`. It then works with `byLabel("Images")` on a
composite field.

**Scope:** the spec lists "file uploads: use `formTester()`" as out of scope. Propose either moving it into scope
or dropping it.

### I6 — Docs (report T4 and T5)

- **T4:** the guide's "With Spring Boot" section (`site/guide.html`, around line 898) names "the dev.jbaby Wicket
  Spring Boot starter's test module" without coordinates. Give `dev.jbaby:wicket-spring-boot-starter-test` and its
  version, and say which Wicket version it needs: the starter 0.3.0 is on Wicket 10, while wicket-testkit 0.4.0
  needs Wicket 11, so the two can't be used together today. HelpDesk creates its tester by hand for that reason.
- **T5:** HelpDesk thought a typed lookup by label was missing. It isn't: `byLabel(text)` is short for
  `locate(FormComponent.class).withLabel(text)`, and `locate(ListMultipleChoice.class).withLabel("Categories")`
  returns a `ListMultipleChoice`. Say so in `byLabel`'s Javadoc and in the guide's locator section, so that a
  reader who needs a specific field type finds it. Only the step to a parameterized type (`ListMultipleChoice<Long>`)
  stays unchecked, because class literals are erased.

## Out of scope

- Shadwick (report S1–S16) and fullstack4j (F1–F9) have their own projects.
- The Wicket bugs W1 (case-sensitive header names in `MockHttpServletRequest`) and W2 (`JavaSerializer` class
  resolution) belong upstream in Apache Wicket. I1 makes W1 invisible to testkit users, but doesn't fix it.
- Spring and `@WicketTest` integration stays with the Wicket Spring Boot starter's test module, as the spec says.
