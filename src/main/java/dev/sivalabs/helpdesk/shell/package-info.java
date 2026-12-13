/// # Shell
/// > Frame every page of the application: the sidebar with the navigation a user's role allows, the breadcrumb,
/// > the account menu and the messages left by the last action.
///
/// The pages of the other slices extend its layout. Its spec (REQ-008, "Application shell") follows once the
/// Thymeleaf layout is gone; until then it links to Thymeleaf and Wicket pages alike, by URL.
@ApplicationModule(displayName = "Shell")
package dev.sivalabs.helpdesk.shell;

import org.springframework.modulith.ApplicationModule;
