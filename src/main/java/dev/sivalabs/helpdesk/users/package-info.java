/// # Users
/// > The accounts people sign in with, their roles, and who may do what.
///
/// `users` has no pages: staff members and residents get their accounts through `staff` and `residents`, which call
/// its control (`UserAccounts`) in their own transactions. Its boundary is where Spring Security reaches it, to look an
/// account up at sign-in, to sign out an account that was deactivated since, and to report sign-ins and sign-outs.
/// `AccessPolicy` answers the `@PreAuthorize` checks of
/// every other component's boundary.
///
/// ## Operations
/// - `sign-in`: look up the account a person or an AI client signs in with (`UserDetailsLookup`)
/// - `sign-out-deactivated`: end the session of an account that was deactivated (`SignOutDeactivatedConfig`)
/// - `keep-accounts`: create, change, deactivate and activate an account, for `staff` and `residents` (`UserAccounts`)
/// - `tell-accounts`: tell other components whose account an id is (`UserAccounts`)
/// - `tell-signed-in-user`: tell other components who is signed in (`AuthUtils`)
/// - `decide-permission`: tell whether a user may do something (`AccessPolicy`)
///
/// ## Requirements
/// ### R1: Sign in
/// - R1.1 — When a person signs in with the email and password of an active account, the component shall accept them,
///   ignoring the case of the email.
/// - R1.2 — If no account has the email, or the password is not the account's, then the component shall refuse the
///   sign-in.
/// - R1.3 — If the account is deactivated, then the component shall refuse the sign-in in the same way as for a wrong
///   password.
/// - R1.4 — When an AI client sends a request with an email and password, the component shall accept or refuse them by
///   the same rules (R1.1, R1.2, R1.3), with every request.
/// - R1.5 — When someone signs in, fails to sign in or signs out, the component shall log it without an email or
///   password.
///
/// ### R2: Sign out a deactivated account
/// - R2.1 — When a signed-in user's account is deactivated, the component shall end their session: their next request
/// is
///   answered as a visitor's.
/// - R2.2 — When an account is deactivated, the component shall keep every other user signed in.
/// - R2.3 — When an account is activated again before its user's next request, the component shall keep them signed in.
///   _(why: they may sign in again anyway; decided on 2027-01-01)_
///
/// ### R3: Keep the accounts
/// - R3.1 — When an account is created, the component shall store it as active, with its role, its name trimmed, and
/// its
///   email trimmed and in lower case.
/// - R3.2 — When an account is created, the component shall store a hash of its password, never the password.
/// - R3.3 — If another account has the email, ignoring case, then the component shall refuse to create the account.
///   _(why: the email signs the user in, whatever their role)_
/// - R3.4 — When an account's name and email are changed, the component shall store both trimmed, and the email in
/// lower
///   case.
/// - R3.5 — When an account is changed with its own email in another case, the component shall accept the change.
/// - R3.6 — If another account has the new email, ignoring case, then the component shall refuse the change and keep
/// the
///   account as it was.
/// - R3.7 — When an account is deactivated or activated, the component shall store that, and change nothing when it
///   already was.
/// - R3.8 — If an account that is changed, deactivated or activated does not exist, then the component shall report
///   that the user was not found.
///
/// ### R4: Tell about the accounts
/// - R4.1 — The component shall list the accounts with a role, active and inactive, ordered by name.
/// - R4.2 — The component shall tell the name, the email and whether it is active for each account asked for, and leave
///   out an id that is no account's.
/// - R4.3 — The component shall tell the name alone in the same way (R4.2).
/// - R4.4 — The component shall tell the account with an id, or that there is none.
///
/// ### R5: Tell who is signed in
/// - R5.1 — While a user is signed in, the component shall tell their id.
/// - R5.2 — If nobody is signed in where a user is required, then the component shall refuse access.
/// - R5.3 — While a user is signed in, the component shall tell the name and email they signed in with, also when an
///   administrator changes them meanwhile. _(why: seeing the old ones until the next sign-in does no harm; decided on
///   2027-01-01)_
///
/// ### R6: Decide who may do what
/// - R6.1 — The component shall let an ADMIN and a USER create tickets, but not a STAFF.
/// - R6.2 — The component shall let only a USER open the list of their own tickets.
/// - R6.3 — The component shall let only a STAFF open the list of the tickets assigned to them.
/// - R6.4 — The component shall let an ADMIN see and comment on every ticket, a STAFF those assigned to them, and a
///   USER those they raised.
/// - R6.5 — The component shall let an ADMIN change the status of every ticket, a STAFF of those assigned to them, and
/// a
///   USER of none.
/// - R6.6 — If a user is connected with a ticket in a way that does not count for their role, such as a STAFF who
/// raised
///   it, then the component shall not let them see it, comment on it or change its status.
/// - R6.7 — The component shall let only an ADMIN list all tickets, assign a ticket, change its details, manage
///   residents and staff members, manage categories, and view analytics.
/// - R6.8 — If nobody is signed in, then the component shall allow none of this.
///
/// ## Events
/// - publishes nothing
/// - listens to Spring Security's sign-ins, failed sign-ins and sign-outs (R1.5)
///
/// ## Calls
/// - nothing
///
/// ## Entities
/// - `UserEntity`: an account with its name, email, password hash, role and whether it is active
///
/// ## Out of scope
/// - the sign-in page and where signing in and out leads (`shell`)
/// - which addresses a visitor may open, and that only an ADMIN may open those under `/admin` (`WebSecurityConfig`)
/// - checking the values of a new or changed account, and a person's profile (`staff`, `residents`)
/// - changing or resetting a password
/// - managing administrators: one is created with the database
@ApplicationModule(displayName = "Users")
package dev.sivalabs.helpdesk.users;

import org.springframework.modulith.ApplicationModule;
