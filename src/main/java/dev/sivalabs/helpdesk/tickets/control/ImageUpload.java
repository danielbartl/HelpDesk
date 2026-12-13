package dev.sivalabs.helpdesk.tickets.control;

/** An image the user picked, read from the request. */
public record ImageUpload(String fileName, byte[] data) {}
