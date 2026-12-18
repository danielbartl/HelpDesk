# assistant — capability brief

> Reconstructed on 2026-12-14 with the `capability-brief` skill (airails.dev) from the `assistant` spec, as if written
> at inception. Inception input, not a source of truth: the spec in the slice's `package-info.java` is authoritative
> and this brief is not kept in sync.

## Capability
- name: `assistant`
- kind: new
- goal: a signed-in resident, staff member or administrator gets answers from the community's own documents, and a resident or administrator raises a ticket by describing the problem
- responsibility: answer questions only from the community's documents, and create a ticket drafted in the conversation only when the person confirms it

## Actors
- primary: a signed-in resident, staff member or administrator
- supporting: the chat model — external; answers questions and drafts tickets
- supporting: the community's documents — external; the sections closest to a question
- supporting: categories — capability `categories`; the active categories a drafted ticket may be filed under
- supporting: tickets — capability `tickets`; creating a confirmed draft as a ticket

## Main scenario
1. `ask-assistant` — the person asks a question.
2. The system shows the question at once and answers it in the background, showing that an answer is being written until it is there, also when the person opens the assistant again meanwhile.
3. The system gives the chat model the 4 sections of the community's documents closest to the question and the last 10 turns before it, leaving out failed answers, so that a follow-up question is understood; it tells the model to answer questions about the community only from those sections and to say that it does not know when they do not hold the answer.
4. The system shows the answer with those sections as its sources, as "Document - Section".
5. `propose-ticket` — when a resident or an administrator describes a problem, the chat model drafts a ticket; the system shows the draft under the answer with its title, category, priority and description, and creates nothing.
6. `create-ticket-from-draft` — the person confirms the draft.
7. The system creates the ticket through capability `tickets`, raised by the person, as if they had reported it themselves; it says so in the conversation with the ticket's number and links the draft to the ticket.
8. The system returns the conversation: its most recent 40 turns, oldest first, each answer with its sources and drafts; when it is empty, "How can I help?".

## Inputs
- question: text; required; invalid when: blank or longer than 2000 characters
- draft: title, category, priority (low, medium, high, critical), description; required: all; invalid when: the title is longer than 200 characters, the description longer than 5000, or the category is not active

## Extensions
- 1a. the question is blank or longer than 2000 characters -> reject it with "Type a question" or "Questions must be at most 2000 characters", and do not ask the chat model
- 1b. the person is not signed in -> send them to sign in
- 3a. the chat model cannot be reached or fails -> answer with an apology that the service is not available, shown as an error
- 5a. the person is a staff member -> give the chat model no way to draft a ticket, and tell it that it cannot raise tickets for them
- 5b. the draft is invalid -> do not show it, and tell the chat model what to fix
- 6a. the draft is confirmed again -> create its ticket once only
- 6b. the draft is not in the person's conversation -> refuse it as not found
- 6c. anyone but a resident or an administrator confirms a draft -> refuse
- 7a. the draft's category was deactivated after it was drafted -> create no ticket and say so in the conversation
- *a. (optional) `start-new-conversation` — the person starts a new conversation -> forget the current one
- *b. (optional) the browser runs no scripts -> offer a link in place of the answer being written, which shows the conversation again with the answer once it is there
- *c. the person stops responding -> keep the conversation until they sign out

## Lifecycle
- one conversation per signed-in person, started by their first question, keeping its most recent 40 turns, until they sign out or start a new conversation

## Entities
- Conversation, with its turns and drafts

## Out of scope
- the community's documents themselves: loading and searching them
- keeping conversations beyond signing out
- answers shown while they are being written

## Decisions
- record: answers come only from the community's documents _(rejected: the chat model's general knowledge)_
- record: a drafted ticket is created only when the person confirms it _(rejected: the chat model creating tickets itself)_
- record: the conversation is kept until sign-out, not stored _(rejected: keeping conversations across sign-ins)_

## Open issues
- none
