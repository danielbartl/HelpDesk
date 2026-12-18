package dev.sivalabs.helpdesk.users.entity;

import java.time.Instant;
import org.springframework.modulith.NamedInterface;

/** An account, without role-specific profile details. */
@NamedInterface("entity")
public record UserAccount(Long id, String name, String email, Role role, boolean active, Instant createdAt) {}
