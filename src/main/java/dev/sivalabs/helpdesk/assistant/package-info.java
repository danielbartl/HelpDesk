/// # Assistant
/// > Answer the community's questions from its own documents, and let residents and administrators raise a ticket by
/// > describing the problem in the conversation.
///
/// A chat model answers from the knowledge base sections closest to the question (retrieval-augmented generation).
/// The conversation is kept in the signed-in user's HTTP session, not in the database.
///
/// ## Operations
/// - `ask-assistant`: ask a question, answered in the background (`Assistant.ask`, `AssistantPage`)
/// - `propose-ticket`: the model drafts a ticket for the user to confirm (`TicketTools.listCategories`,
///   `TicketTools.proposeTicket`)
/// - `create-ticket-from-draft`: the user creates a drafted ticket (`Assistant.createTicket`, `AssistantPage`)
/// - `start-new-conversation`: forget the conversation (`AssistantPage`)
///
/// ## Requirements
/// ### R1: Answers from the knowledge base
/// - R1.1 — When a signed-in user asks a question, the component shall answer it from the 4 knowledge base sections
///   closest to the question, and list those sections as the answer's sources, as "Document - Section".
/// - R1.2 — The component shall tell the model to answer questions about the community only from those sections, and to
///   say that it does not know when they do not hold the answer.
/// - R1.3 — The component shall give the model the last 10 turns before the question, leaving out failed answers, so
/// that
///   a follow-up question is understood.
/// - R1.4 — If the model cannot be reached or fails, then the component shall answer with an apology that says the AI
///   service is not available, shown as an error.
/// - R1.5 — If a question is blank or longer than 2000 characters, then the component shall reject it ("Type a
/// question",
///   "Questions must be at most 2000 characters") and not ask the model.
///
/// ### R2: The conversation
/// - R2.1 — When a question is sent, the component shall show it at once and answer it in the background, showing that
/// an
///   answer is being written until the answer is there, also when the page is opened again meanwhile.
/// - R2.2 — The component shall keep the conversation, its most recent 40 turns, for the signed-in user until they sign
///   out or start a new conversation.
/// - R2.3 — When the user starts a new conversation, the component shall forget the current one.
/// - R2.4 — The component shall open the assistant to every signed-in user, and send anyone else to sign in.
/// - R2.5 — Where the browser runs no JavaScript, the component shall offer a link in place of the answer being
/// written,
///   which shows the conversation again, with the answer once it is there.
///
/// ### R3: Tickets through the conversation
/// - R3.1 — While the signed-in user is an ADMIN or a USER, the component shall give the model tools to list the active
///   categories and to propose a ticket, tell it never to say that a ticket has been created, and invite the user to
///   describe a problem.
/// - R3.2 — While the signed-in user is STAFF, the component shall give the model no ticket tools and tell it that it
///   cannot raise tickets for them.
/// - R3.3 — When the model proposes a ticket, the component shall show it under the answer as a draft, with its title,
///   category, priority and description, and create nothing.
/// - R3.4 — If a proposed ticket has no title or one over 200 characters, no description or one over 5000
///   characters, a priority other than LOW, MEDIUM, HIGH or CRITICAL, or a category that is not active, then the
/// component
///   shall not propose it and tell the model what to fix.
/// - R3.5 — When the user creates a drafted ticket, the component shall create it as raised by them, as the New Ticket
/// page
///   does, say so in the conversation with its number, and link the draft to the ticket.
/// - R3.6 — The component shall create a draft's ticket once, however often the user asks, also at the same time.
/// - R3.7 — If a draft is not one of the user's conversation, then the component shall refuse it as not found.
/// - R3.8 — If a draft's category was deactivated after the draft was proposed, then the component shall not create the
///   ticket and say so in the conversation.
/// - R3.9 — If anyone but an ADMIN or a USER creates a ticket from a draft, then the component shall refuse.
/// - R3.10 — If a draft's ticket could not be stored, then the component shall not say that it was created, and let the
///   user create it again.
///
/// ## Events
/// - publishes nothing
/// - listens to nothing
///
/// ## Calls
/// - `KnowledgeBase` from `knowledgebase`: the sections closest to a question (R1.1)
/// - `CategoryCatalog` (control) from `categories`: the active categories (R3.1, R3.4)
/// - `TicketDesk` from `tickets`: creating a drafted ticket (R3.5, R3.8)
/// - `AccessPolicy` from `users`: who may raise tickets (R3.1, R3.2, R3.9)
///
/// ## Entities
/// - `Conversation`, in the HTTP session: its `ChatTurn`s, the questions being answered (`PendingReply`), the
///   `TicketDraft`s proposed and the tickets created from them
///
/// ## Out of scope
/// - the knowledge base itself: loading and searching the documents (`knowledgebase`)
/// - keeping conversations beyond the session, and answers streamed as they are written
@ApplicationModule(displayName = "Assistant")
package dev.sivalabs.helpdesk.assistant;

import org.springframework.modulith.ApplicationModule;
