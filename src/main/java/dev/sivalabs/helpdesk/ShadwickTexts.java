package dev.sivalabs.helpdesk;

/**
 * Where HelpDesk words Shadwick's texts its own way ({@code ShadwickTexts.properties}): the error pages as HelpDesk's
 * own were, and a refused sign-in as the Thymeleaf page said it. The application looks these up before a component's
 * own properties, which would otherwise win over the application's.
 */
final class ShadwickTexts {
    private ShadwickTexts() {}
}
