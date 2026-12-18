package dev.sivalabs.helpdesk.knowledgebase.entity;

import org.springframework.modulith.NamedInterface;

/** A section of a knowledge base document that matched a question. */
@NamedInterface("entity")
public record KnowledgeSnippet(String source, String documentTitle, String section, String text, double score) {}
