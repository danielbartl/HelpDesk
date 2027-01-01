/// # Users
/// > The accounts people sign in with, their roles, and who may do what.
///
/// `users` has no pages: staff members and residents get their accounts through `staff` and `residents`, which call
/// its control (`UserAccounts`) in their own transactions. Its boundary is where Spring Security reaches it, to look an
/// account up at sign-in, to sign out an account that was deactivated since, and to report sign-ins and sign-outs.
/// `AccessPolicy` answers the `@PreAuthorize` checks of
/// every other component's boundary.
@ApplicationModule(displayName = "Users")
package dev.sivalabs.helpdesk.users;

import org.springframework.modulith.ApplicationModule;
