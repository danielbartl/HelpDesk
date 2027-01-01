/// # Residents
/// > Keep the residents of the community: their accounts and their profiles with flat number and contact details.
///
/// ## Operations
/// - `list-residents`: list every resident with their profile (`Residents.findResidents`)
/// - `add-resident`: give a new resident an account and a profile (`Residents.createResident`)
/// - `update-resident`: change a resident's details, all but the password (`Residents.updateResident`)
/// - `deactivate-resident`: stop a resident from signing in (`Residents.setResidentActive`)
/// - `activate-resident`: let a deactivated resident sign in again (`Residents.setResidentActive`)
///
/// ## Requirements
/// ### R1: List residents
/// - R1.1 — The component shall list every resident, active and inactive, ordered by name.
/// - R1.2 — The component shall list each resident with their email, flat number and mobile.
/// - R1.3 — The component shall not list staff members or administrators.
///
/// ### R2: Add a resident
/// - R2.1 — When a resident is added, the component shall list them, with their email in lower case.
/// - R2.2 — When a resident is added, the component shall let them sign in with their email and initial password.
/// - R2.3 — When a resident is added, the component shall store their flat number, mobile and permanent address
/// trimmed.
/// - R2.4 — When a resident is added with a blank permanent address, the component shall store them without one.
/// - R2.5 — If the name, email, initial password, flat number or mobile is blank, then the component shall reject the
///   resident.
/// - R2.6 — If the email is not a valid email address, then the component shall reject the resident.
/// - R2.7 — If the initial password is shorter than 8 characters, then the component shall reject the resident.
/// - R2.8 — If the mobile is not 10 to 15 digits with an optional leading +, then the component shall reject the
/// resident.
///   Spaces around the mobile are trimmed before it is checked.
/// - R2.9 — If the name is longer than 100 characters, the flat number longer than 20 or the permanent address
///   longer than 500, then the component shall reject the resident.
/// - R2.10 — If another user already has the email, ignoring case, then the component shall reject the resident.
///   _(why: the email signs the user in)_
/// - R2.11 — If the initial password is longer than 72 bytes, which are 72 characters without accents or symbols, then
///   the component shall reject the resident. _(why: BCrypt, which hashes it, takes no more)_
///
/// ### R3: Only an admin manages residents
/// - R3.1 — If anyone but an ADMIN lists or adds residents, then the component shall refuse.
/// - R3.2 — If anyone but an ADMIN opens the resident pages, then the component shall refuse access.
/// - R3.3 — If anyone but an ADMIN updates, deactivates or activates a resident, then the component shall refuse.
///
/// ### R4: Update a resident
/// - R4.1 — When a resident is updated, the component shall list them with the new name, email in lower case, flat
///   number, mobile and permanent address.
/// - R4.2 — When a resident is updated, the component shall store their flat number, mobile and permanent address
///   trimmed.
/// - R4.3 — When a resident is updated with a blank permanent address, the component shall store them without one.
/// - R4.4 — When a resident is updated, the component shall keep their password.
/// - R4.5 — When a resident is updated with their own email in another case, the component shall accept the update.
/// - R4.6 — When an inactive resident is updated, the component shall store the new details and keep them inactive.
/// - R4.7 — If the name, email, flat number, mobile or permanent address breaks a rule of R2.5, R2.6, R2.8 or R2.9,
///   then the component shall reject the update.
/// - R4.8 — If another user already has the email, ignoring case, then the component shall reject the update.
/// - R4.9 — If the id is not a resident's, then the component shall report that the resident was not found and change
///   nothing.
///
/// ### R5: Deactivate and activate a resident
/// - R5.1 — When a resident is deactivated, the component shall list them as inactive and refuse them sign-in.
/// - R5.2 — When a signed-in resident is deactivated, the component shall sign them out: their next request is
///   answered as a visitor's. _(why: someone who moved out shouldn't keep access for as long as a session lasts)_
/// - R5.3 — When a resident is deactivated, the component shall refuse them through an AI client too.
/// - R5.4 — When an inactive resident is deactivated again, the component shall change nothing.
/// - R5.5 — When an inactive resident is activated, the component shall list them as active and let them sign in with
///   their email and password.
/// - R5.6 — If the id is not a resident's, then the component shall report that the resident was not found and change
///   nothing.
///
/// ## Events
/// - publishes nothing
/// - listens to nothing
///
/// ## Calls
/// - `UserAccounts.findUsersByRole` from `users` (R1)
/// - `UserAccounts.createUser` from `users` (R2)
/// - `UserAccounts.findById`, `updateNameAndEmail` and `setActive` from `users` (R4, R5); `users` signs a deactivated
///   account out (R5.2)
///
/// ## Entities
/// - `ResidentProfileEntity`: a resident's flat number, mobile and permanent address, keyed by their user
///
/// ## Out of scope
/// - changing or resetting a resident's password
/// - signing in and the account itself (`users`)
/// - a resident's tickets (`tickets`): a deactivated resident's stay as they are and are still worked on
/// - whether a deactivated resident gets emails (`notifications`)
@ApplicationModule(displayName = "Residents")
package dev.sivalabs.helpdesk.residents;

import org.springframework.modulith.ApplicationModule;
