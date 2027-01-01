/// # Staff
/// > Keep the staff members who work on tickets: their accounts, their contact details and the categories they
/// > handle.
///
/// ## Operations
/// - `list-staff`: list every staff member with their profile and categories (`Staff.findStaffMembers`)
/// - `add-staff-member`: give a new staff member an account and a profile (`Staff.createStaffMember`)
/// - `update-staff-member`: change a staff member's details and categories (`Staff.updateStaffMember`)
/// - `deactivate-staff-member`: stop a staff member from signing in and taking tickets
///   (`Staff.setStaffActive`)
/// - `activate-staff-member`: let a deactivated staff member work again (`Staff.setStaffActive`)
/// - `offer-staff`: tell other components who can take a category's tickets (`StaffDirectory`)
///
/// ## Requirements
/// ### R1: List staff
/// - R1.1 — The component shall list every staff member, active and inactive, ordered by name.
/// - R1.2 — The component shall list each staff member with their email, mobile and the categories they handle.
/// - R1.3 — The component shall not list residents or administrators.
///
/// ### R2: Add a staff member
/// - R2.1 — When a staff member is added, the component shall list them, with their email in lower case and handling no
///   category.
/// - R2.2 — When a staff member is added, the component shall let them sign in with their email and initial password.
/// - R2.3 — When a staff member is added, the component shall store their mobile and permanent address trimmed.
/// - R2.4 — When a staff member is added with a blank permanent address, the component shall store them without one.
/// - R2.5 — If the name, email, initial password or mobile is blank, then the component shall reject the staff member.
/// - R2.6 — If the email is not a valid email address, then the component shall reject the staff member.
/// - R2.7 — If the initial password is shorter than 8 characters, then the component shall reject the staff member.
/// - R2.8 — If the mobile is not 10 to 15 digits with an optional leading +, then the component shall reject the staff
///   member. Spaces around the mobile are trimmed before it is checked.
/// - R2.9 — If the name is longer than 100 characters or the permanent address longer than 500, then the component
/// shall
///   reject the staff member.
/// - R2.10 — If another user already has the email, ignoring case, then the component shall reject the staff member.
/// - R2.11 — If the initial password is longer than 72 bytes, which are 72 characters without accents or symbols, then
///   the component shall reject the staff member. _(why: BCrypt, which hashes it, takes no more)_
///
/// ### R3: Update a staff member
/// - R3.1 — When a staff member is updated, the component shall store their name, email in lower case, mobile,
/// permanent
///   address and categories.
/// - R3.2 — When a staff member is updated with no categories, the component shall store them handling none.
/// - R3.3 — If a category that the staff member does not handle yet is inactive, then the component shall reject the
///   update. _(why: nobody should start on a category that takes no new tickets)_
/// - R3.4 — When a staff member is updated, the component shall let them keep a category they handle that was
/// deactivated
///   since. _(why: saving other changes must not drop it silently)_
/// - R3.5 — If the name, email, mobile or permanent address breaks a rule of R2.5, R2.6, R2.8 or R2.9, then the
/// component
///   shall reject the update.
/// - R3.6 — If another user already has the email, ignoring case, then the component shall reject the update.
/// - R3.7 — If the id is not a staff member's, then the component shall report that the staff member was not found.
///
/// ### R4: Deactivate and activate a staff member
/// - R4.1 — When a staff member is deactivated, the component shall list them as inactive and refuse them sign-in.
/// - R4.2 — When an active staff member is deactivated, the component shall publish `StaffDeactivatedEvent`, so that
/// their
///   open tickets are handed over.
/// - R4.3 — When an inactive staff member is deactivated again, the component shall publish nothing.
/// - R4.4 — When an inactive staff member is activated, the component shall list them as active and let them sign in.
/// - R4.5 — When a signed-in staff member is deactivated, the component shall sign them out: their next request is
///   answered as a visitor's.
/// - R4.6 — If the id of someone who is deactivated or activated is not a staff member's, then the component shall
/// report
///   that the staff member was not found.
///
/// ### R5: Offer staff to other components
/// - R5.1 — The component shall offer the ids of the active staff members who handle a category, in ascending order.
/// - R5.2 — The component shall tell whether an id is an active staff member's.
///
/// ### R6: Only an admin manages staff
/// - R6.1 — If anyone but an ADMIN adds, updates, deactivates or activates a staff member, then the component shall
/// refuse.
/// - R6.2 — If anyone but an ADMIN opens the staff pages, then the component shall refuse access.
///
/// ## Events
/// - publishes `StaffDeactivatedEvent` (R4.2), within the deactivating transaction
/// - listens to nothing
///
/// ## Calls
/// - `UserAccounts` from `users`: the accounts (R1, R2, R3, R4); `users` signs a deactivated account
///   out (R4.5)
/// - `CategoryCatalog` (control) from `categories`: the category names and which are active (R1.2, R3.3)
///
/// ## Entities
/// - `StaffProfileEntity`: a staff member's mobile and permanent address, keyed by their user
/// - `staff_categories` (`StaffCategoryRepository`): the categories each staff member handles
///
/// ## Out of scope
/// - handing over a deactivated staff member's tickets (`tickets`)
/// - signing in and the account itself (`users`)
/// - the categories themselves (`categories`)
@ApplicationModule(displayName = "Staff")
package dev.sivalabs.helpdesk.staff;

import org.springframework.modulith.ApplicationModule;
