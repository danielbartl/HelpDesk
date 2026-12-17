/// # Categories
/// > Keep the list of maintenance categories that tickets are filed under and staff members handle.
///
/// ## Operations
/// The pages reach the first five through the boundary's `Categories`, which adds the transaction and the ADMIN
/// check; `CategoryCatalog` in `control` holds the rules, and other components call it directly.
/// - `list-categories`: list every category, active or not (`Categories.findAllCategories`)
/// - `add-category`: add a category with a name and an optional description (`Categories.createCategory`)
/// - `update-category`: rename a category or change its description (`Categories.updateCategory`)
/// - `deactivate-category`: stop offering a category for new tickets and staff (`Categories.setActive`)
/// - `activate-category`: offer a deactivated category again (`Categories.setActive`)
/// - `offer-categories`: tell other slices which categories exist and which are active
///   (`CategoryCatalog.findAllCategories`, `CategoryCatalog.findActiveCategories`,
///   `CategoryCatalog.isActiveCategory`, each a `Category` record)
///
/// ## Requirements
/// ### R1: List categories
/// - R1.1 — The slice shall list every category, active and inactive, ordered by name.
///
/// ### R2: Add a category
/// - R2.1 — When a category is added, the slice shall store it as active, with its name trimmed.
/// - R2.2 — When a category is added with a blank description, the slice shall store it without a description.
/// - R2.3 — If the name is blank, then the slice shall reject the category.
/// - R2.4 — If the name is longer than 100 characters or the description longer than 500, then the slice shall
///   reject the category.
/// - R2.5 — If another category has the same name, ignoring case, then the slice shall reject the category.
///
/// ### R3: Update a category
/// - R3.1 — When a category is updated, the slice shall store its new name and description.
/// - R3.2 — If another category has the new name, ignoring case, then the slice shall reject the update.
/// - R3.3 — When a category is updated with its own name in another case, the slice shall accept the update.
/// - R3.4 — If the category does not exist, then the slice shall report it as not found.
///
/// ### R4: Deactivate and activate a category
/// - R4.1 — When a category is deactivated, the slice shall no longer offer it as active.
/// - R4.2 — When a category is deactivated, the slice shall still list it.
/// - R4.3 — When a deactivated category is activated, the slice shall offer it as active again.
///
/// ### R5: Only an admin manages categories
/// - R5.1 — If anyone but an ADMIN adds, updates, deactivates or activates a category, then the slice shall refuse.
/// - R5.2 — If anyone but an ADMIN opens the category pages, then the slice shall refuse access.
///
/// ### R6: Offer categories to other slices
/// - R6.1 — The slice shall offer the active categories, ordered by name.
/// - R6.2 — The slice shall tell whether a category exists and is active.
///   _(why: new tickets may only be filed under an active category)_
///
/// ## Events
/// - publishes nothing
/// - listens to nothing
///
/// ## Entities
/// - `CategoryEntity`: one category with its name, description and whether it is active
///
/// ## Out of scope
/// - deleting a category: tickets keep the category they were filed under
/// - which staff members handle a category (`staff`)
/// - the tickets filed under a category (`tickets`)
@ApplicationModule(displayName = "Categories")
package dev.sivalabs.helpdesk.categories;

import org.springframework.modulith.ApplicationModule;
