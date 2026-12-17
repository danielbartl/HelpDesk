# BCE on Spring Modulith: the categories spike

Step 2 of the fullstack4j roadmap (2026-12-17). It moves `categories` to Adam Bien's BCE, as airails' `bce` skill
states it, on Spring Modulith, and settles what the fullstack4j starter (step 3) and skill (step 4) take over.
Branch `spike/bce-categories`.

## The shape of a business component (BC)

A BC is a Spring Modulith module: a direct subpackage of the application's package, named after a domain concept.

| Package | Holds | Seen from other BCs |
|---|---|---|
| `<bc>` | `package-info.java` only: the spec and `@ApplicationModule` | no |
| `<bc>.boundary` | Pages, endpoints, the facade (`Categories`) with `@Transactional` and `@PreAuthorize`, and the bean that mounts the pages (`CategoryPageMounts`) | **never** |
| `<bc>.control` | The logic (`CategoryCatalog`), without transactions or authorization; `@NamedInterface("control")` | yes |
| `<bc>.entity` | Entities with their behaviour (`CategoryEntity` checks its name), repositories, records; the records others use are exposed on their own (`@NamedInterface("entity")` on `Category`) | the exposed types |

- **Calls between BCs** go to control and use entity types. They run in the caller's transaction, and the caller's
  boundary has already checked who may do what. `tickets`, `staff` and `assistant` now call `CategoryCatalog` and
  receive `Category` records. `CategoryAPI` and `CategoryDto` are gone.
- **Events**: control publishes them, and the record lives in entity, exposed on its own
  (`@NamedInterface("events")`). The listening BC receives one in its **boundary**: bce counts another system or a
  schedule as an outside actor, and keeps transactions "never in control or entity", while
  `@ApplicationModuleListener` opens one. The listener calls control, as a page does. `staff` → `tickets`
  (`StaffDeactivatedEvent`) has the publishing side in this shape already; `TicketService.onStaffDeactivated` moves to
  tickets' boundary in step 6.
- **Mounting pages**: Spring Modulith checks the root package too, so the Wicket application can no longer mount
  pages from a boundary that isn't exposed. Each BC's boundary contributes a `PageMounts` bean
  (`shell.boundary.PageMounts`), and `HelpDeskWicketApplication` calls every one in `init()`.
- **Rules**: in the entity where its data is (`CategoryEntity.validName`), in control where they need other records
  (unique names). Control checks a name with the entity's rule before comparing it with the others'. Changing the
  entity first would let Hibernate flush it before the comparison's query, and the database's unique constraint would
  answer instead of the BC.

## Rules (`ArchUnitTests`, for the BCs in `BCE_COMPONENTS`)

1. Every class is in `boundary`, `control` or `entity`. Dependencies within a BC point boundary → control → entity
   (`bceSlicesKeepTheirLayersAndDirection`).
2. Other components, the root package included, use a BC's control and entity only. An entity uses other entities
   only (`bceComponentsAreUsedThroughTheirControlAndEntityOnly`).
3. A BC uses no other BC's boundary but the layout's (`bceComponentsUseNoOtherBoundaryButTheLayout`).
4. `@Transactional` and `@PreAuthorize` appear only in the boundary
   (`bceComponentsKeepTransactionsAndAuthorizationInTheirBoundary`).
5. No `*Service`, `*Impl`, `*Manager`, `*Creator` or `*Control` names (`bceComponentsNameTypesAfterTheirResponsibility`).
6. `@Entity` types and repositories live in `entity` (`bceComponentsKeepPersistenceInTheirEntityLayer`).
7. Spring Modulith's `verify()`: no cycles, and only the named interfaces cross a BC's border.

Rules 2 and 4 were checked against deliberate violations: a transaction in `CategoryCatalog`, and a tickets page
using `Categories`. Both failed as they should, and `verify()` flagged the second as well.

## For the starter (step 3)

- `Fullstack4jRules` gets rules 1–6 for every BC, replacing the `internal` rules. Taikai's service rules (names
  ending in `Service`, `@Service`) contradict rule 5 and go. HelpDesk's facade and control are `@Component`s.
- The starter offers the mounting contract, such as a `WicketMounts` interface whose beans the starter calls when the
  application initialises. A BC then depends on a library type instead of on another BC's boundary
  (`shell.boundary.PageMounts` here).

## Decisions (2026-12-17)

1. **The shared layout is the one exception.** Every page extends `shell.boundary.HelpDeskPage` and uses `Fields`,
   `AddLink` and the rest, although bce says a BC's boundary is never used by another component. fullstack4j allows
   exactly one such component, the layout (`LAYOUT = "shell"`), for composing pages. Moving the shared Wicket pieces
   out of the BC structure was rejected: it moves about 15 classes and gains nothing a reader would notice.
2. **Only the records others use cross the border.** bce lets other components use a BC's entity layer; fullstack4j
   exposes only the records and events they need, each with a type-level `@NamedInterface` (`Category`,
   `StaffDeactivatedEvent`). JPA entities and repositories stay private to their BC. Exposing the whole `entity`
   package was rejected: it would let another BC bypass control's rules.
3. **Reads outside a transaction.** A page of another BC that calls `CategoryCatalog` directly runs without a
   transaction; each repository call is one. A boundary that needs several reads to agree opens its own transaction.
