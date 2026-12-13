package dev.sivalabs.helpdesk.staff.entity;

import org.springframework.modulith.NamedInterface;

/**
 * Published in-process, within the deactivating transaction, when an active staff member is deactivated, so their open
 * work can be handed to someone else.
 */
@NamedInterface("events")
public record StaffDeactivatedEvent(Long staffId) {}
