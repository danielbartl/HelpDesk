/// # Shell
/// > Frame the application: the layout every signed-in page extends, with the navigation the user's role allows,
/// > signing in, and the pages shown when a request is refused, leads nowhere or fails.
///
/// The pages of the other components extend its layouts: `HelpDeskPage` once signed in, `PublicPage` for visitors.
/// Spring Security checks the credentials and keeps the session; the component shows its pages.
///
/// ## Operations
/// - `frame-page`: the layout of every signed-in page (`HelpDeskPage`)
/// - `sign-in`: the sign-in page, posting to Spring Security's form login at `/login` (`LoginPage`)
/// - `sign-out`: from the account menu, posting to Spring Security's `/logout` (`HelpDeskPage`)
/// - `show-error`: Shadwick's error pages, which the servlet container shows for a 403, 404 or 500
///   (`HelpDeskWicketApplication`, `WicketConfig`)
///
/// ## Requirements
/// ### R1: Layout and navigation
/// - R1.1 — The component shall offer every signed-in user Home and Assistant in the navigation.
/// - R1.2 — While the user is a USER, the component shall also offer My Tickets and New Ticket.
/// - R1.3 — While the user is STAFF, the component shall also offer Assigned to Me.
/// - R1.4 — While the user is an ADMIN, the component shall also offer All Tickets and New Ticket, and an
/// Administration
///   group with Analytics, Categories, Residents and Staff.
/// - R1.5 — The component shall show a page's title as its heading, in the browser's tab as "Title - HelpDesk", and as
///   the last level of a breadcrumb that starts at Home, and mark the page's navigation entry as the current one.
/// - R1.6 — The component shall show the signed-in user's name and email in an account menu, which signs them out and
///   takes them to the landing page.
/// - R1.7 — When an action leaves a message for the next page, such as "Category saved", the component shall show it
/// there.
///
/// ### R2: Signing in
/// - R2.1 — When a visitor signs in with their email and password, the component shall take them to their home page.
/// - R2.2 — If the email or password is wrong, then the component shall show the sign-in page again, saying "Invalid
/// email
///   or password."
/// - R2.3 — When a signed-in user opens the sign-in page, the component shall take them to their home page.
/// - R2.4 — When the sign-in page is opened with `?logout`, the component shall say "You have been logged out."
/// - R2.5 — If someone who is not signed in opens any page but the landing, sign-in and error pages, then the component
///   shall send them to the sign-in page.
///
/// ### R3: Error pages
/// - R3.1 — If a user opens a page or address they may not, then the component shall answer 403 with "403 - Access
///   Denied" and a link to the landing page.
/// - R3.2 — If an address leads nowhere, or names a record that does not exist, then the component shall answer 404
/// with
///   "404 - Page Not Found" and a link to the landing page.
/// - R3.3 — If a request fails unexpectedly, then the component shall answer 500 with "500 - Server Error" and a link
/// to
///   the landing page, without details of the failure.
///
/// ## Events
/// - publishes nothing
/// - listens to nothing
///
/// ## Calls
/// - `AccessPolicy` from `users`: the navigation a user gets (R1.1–R1.4)
///
/// ## Entities
/// - none
///
/// ## Out of scope
/// - checking credentials and keeping the session (Spring Security, `users`)
/// - the pages themselves, which the other components own
@ApplicationModule(displayName = "Shell")
package dev.sivalabs.helpdesk.shell;

import org.springframework.modulith.ApplicationModule;
