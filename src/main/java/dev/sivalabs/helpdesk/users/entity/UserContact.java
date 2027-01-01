package dev.sivalabs.helpdesk.users.entity;

import org.springframework.modulith.NamedInterface;

/** Who to write to: a user's name and email address, and whether the account is active. */
@NamedInterface("entity")
public record UserContact(Long id, String name, String email, boolean active) {}
