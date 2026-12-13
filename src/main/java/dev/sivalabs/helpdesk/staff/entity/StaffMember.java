package dev.sivalabs.helpdesk.staff.entity;

import java.io.Serializable;
import java.time.Instant;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** A staff member with their profile and categories; the profile fields are null for one created without one. */
public record StaffMember(
        Long id,
        String name,
        String email,
        boolean active,
        Set<Long> categoryIds,
        Instant createdAt,
        @Nullable String mobile,
        @Nullable String permanentAddress)
        implements Serializable {}
