/// # Knowledge base
/// > Hold the community's documents and find the sections that answer a question.
///
/// The documents ship with the application, under `knowledge-base/`. Their sections are kept in memory, in a vector
/// store that finds them by meaning with an embedding model, so nothing is kept between runs.
///
/// ## Operations
/// - `load-documents`: load the documents when the application starts and again until that works
///   (`KnowledgeBase.loadOnStartup` and `loadIfMissing`, called by `KnowledgeBaseStartup`)
/// - `search-sections`: find the sections closest to a question (`KnowledgeBase.search`)
///
/// ## Requirements
/// ### R1: Load the documents
/// - R1.1 — When the application has started, the component shall load every Markdown document of the configured
///   location, `helpdesk.knowledge-base.location`.
/// - R1.2 — The component shall load each part of a document under a `##` heading as a section of its own, its text
///   preceded by the document's title and the heading. _(why: the heading says what the text is about)_
/// - R1.3 — The component shall leave out the text before a document's first `##` heading, and a heading without text.
/// - R1.4 — When a document has no `##` heading, the component shall load it whole, as one section named after the
///   document.
/// - R1.5 — When a document has no title, the component shall use its file name as the title.
/// - R1.6 — If the documents cannot be loaded, for example because the embedding model cannot be reached, then the
///   component shall log it, let the application run, search the sections loaded until then, and try again every minute
///   (`helpdesk.knowledge-base.retry-interval`) until the documents are loaded.
/// - R1.7 — Where `helpdesk.knowledge-base.load-on-startup` is off, the component shall load nothing.
/// - R1.8 — The component shall tell whether the documents are loaded.
///
/// ### R2: Find the sections for a question
/// - R2.1 — When asked a question, the component shall return the sections closest to it in meaning, the closest first,
///   and no more than asked for.
/// - R2.2 — The component shall return each section with its document's file name and title, its heading, its text and
///   how close it is.
/// - R2.3 — If the question is blank, then the component shall return nothing.
/// - R2.4 — While nothing is loaded, the component shall return nothing.
///
/// ## Events
/// - publishes nothing
/// - listens to nothing but the application's start (R1.1)
///
/// ## Calls
/// - nothing
///
/// ## Entities
/// - `KnowledgeSnippet`: a section that matched a question, not stored
///
/// ## Out of scope
/// - answering the question, and what to tell the user when the embedding model cannot be reached (`assistant`)
/// - changing the documents while the application runs
@ApplicationModule(displayName = "Knowledge base")
package dev.sivalabs.helpdesk.knowledgebase;

import org.springframework.modulith.ApplicationModule;
