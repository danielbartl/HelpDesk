package dev.sivalabs.helpdesk.tickets.entity;

/** An attachment's bytes and what to serve them as. */
public record AttachmentContent(String fileName, String contentType, byte[] data) {}
