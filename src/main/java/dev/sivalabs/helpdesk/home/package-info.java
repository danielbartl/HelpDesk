/// # Home
/// > Welcome visitors and signed-in users: tell visitors what HelpDesk is and how to sign in, and give each signed-in
/// > user shortcuts to the most common actions of their role.
///
/// ## Operations
/// - `view-landing-page`: what visitors see at the application's address (`LandingPage`)
/// - `view-home-page`: the signed-in user's starting point (`Shortcuts.shortcutsFor`, `HomePage`)
///
/// ## Requirements
/// ### R1: The landing page
/// - R1.1 — When someone who is not signed in opens the application's address, the component shall show what HelpDesk
///   does and a way to sign in.
/// - R1.2 — When a signed-in user opens the application's address, the component shall take them to their home page.
///
/// ### R2: The home page
/// - R2.1 — The component shall welcome the signed-in user by their name, or by the name they signed in with when the
///   account has none.
/// - R2.2 — While the user is a USER, the component shall offer the shortcuts Report an issue, My tickets, Being worked
/// on
///   (their IN_PROGRESS tickets) and Resolved (their RESOLVED tickets), in that order.
/// - R2.3 — While the user is STAFF, the component shall offer the shortcuts Ready to start (their OPEN assigned
///   tickets), In progress (their IN_PROGRESS assigned tickets) and All my assignments, in that order.
/// - R2.4 — While the user is an ADMIN, the component shall offer the shortcuts Unassigned tickets, Critical and open
/// (OPEN
///   tickets of CRITICAL priority), All tickets, New ticket, Analytics, Add staff member and Add resident, in that
///   order.
/// - R2.5 — The component shall offer a shortcut only to a page that `AccessPolicy` lets the user open.
///
/// ## Events
/// - publishes nothing
/// - listens to nothing
///
/// ## Calls
/// - `AccessPolicy` from `users`: which shortcuts a user gets (R2.2–R2.5)
///
/// ## Entities
/// - none: a `Shortcut` is a link with a title, a description and an icon, not kept anywhere
///
/// ## Out of scope
/// - signing in and the layout of the pages (`shell`)
/// - the pages the shortcuts lead to (`tickets`, `analytics`, `staff`, `residents`)
@ApplicationModule(displayName = "Home")
package dev.sivalabs.helpdesk.home;

import org.springframework.modulith.ApplicationModule;
