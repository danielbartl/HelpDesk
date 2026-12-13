package dev.sivalabs.helpdesk.residents.entity;

import java.io.Serializable;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** A resident with their profile; the profile fields are null for a resident created without one. */
public record Resident(
        Long id,
        String name,
        String email,
        boolean active,
        Instant createdAt,
        @Nullable String flatNumber,
        @Nullable String mobile,
        @Nullable String permanentAddress)
        implements Serializable {}
