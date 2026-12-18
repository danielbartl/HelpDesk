/// # Residents
/// > Keep the residents of the community: their accounts and their profiles with flat number and contact details.
///
/// ## Operations
/// - `list-residents`: list every resident with their profile (`Residents.findResidents`)
/// - `add-resident`: give a new resident an account and a profile (`Residents.createResident`)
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
///
/// ### R3: Only an admin manages residents
/// - R3.1 — If anyone but an ADMIN lists or adds residents, then the component shall refuse.
/// - R3.2 — If anyone but an ADMIN opens the resident pages, then the component shall refuse access.
///
/// ## Events
/// - publishes nothing
/// - listens to nothing
///
/// ## Calls
/// - `UserAccounts.findUsersByRole` from `users` (R1)
/// - `UserAccounts.createUser` from `users` (R2)
///
/// ## Entities
/// - `ResidentProfileEntity`: a resident's flat number, mobile and permanent address, keyed by their user
///
/// ## Out of scope
/// - editing or deactivating a resident
/// - signing in and the account itself (`users`)
/// - a resident's tickets (`tickets`)
@ApplicationModule(displayName = "Residents")
package dev.sivalabs.helpdesk.residents;

import org.springframework.modulith.ApplicationModule;
