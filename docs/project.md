# HelpDesk application guide

Use HelpDesk to report a maintenance problem, follow the repair and record when the work is done. To try the workflow with sample data, follow the [demo instructions](../README.md#local-development).

## Find your tickets

Sign in at `/login` with the email address and password your administrator supplied. The shortcuts on `/home` depend on your role.

| Action | Resident (`USER`) | Staff member (`STAFF`) | Administrator (`ADMIN`) |
| --- | --- | --- | --- |
| Open your list | My Tickets · `/tickets/mine` | Assigned to Me · `/tickets/assigned` | All Tickets · `/tickets` |
| Read details, see images and comment | Tickets you raised | Tickets assigned to you | All tickets |
| Create a ticket | Yes | No | Yes |
| Change status | No | Assigned tickets | All tickets |
| Edit details or assign work | No | No | Yes |
| Ask the assistant a question | Yes | Yes | Yes |
| Set up accounts and categories or view analytics | No | No | Yes |

Ticket lists show 20 entries per page, newest first by default. Choose a status to narrow a personal list. Administrators can combine status, priority, category and assignee filters. For example, bookmark `/tickets?status=OPEN&assignee=none` to find open requests still waiting for an owner.

Open a ticket by its number at `/tickets/{id}`. A ticket or image outside your role's view returns **404**. After reassignment, the previous staff member loses access to that ticket.

## Set up a community

1. **Check categories** at `/admin/categories`. The initial seven include Plumbing and Electrical. Add or edit a category here. Deactivating one keeps it on existing tickets and removes it from new requests.
2. **Add staff** at `/admin/staff/new`. Return to **Staff**, edit the new member and select the categories they handle. **New staff start with no categories**, so they receive no automatic assignments until this step.
3. **Add residents** at `/admin/residents/new`. Include the flat number. Return to **Residents** to edit their details, deactivate someone who moved out or activate them again. A deactivated resident or staff member is signed out at once and cannot sign in; a resident's tickets stay as they are. There is no self-registration.
4. **Check unassigned tickets** after adding staff. Assign existing requests from the ticket page. Adding coverage for a category affects automatic assignment on subsequent requests.

Both account forms require a name, a unique email address across all roles, an initial password of at least eight characters and a mobile number of 10–15 digits with an optional leading `+`. The permanent address is optional.

## Report and resolve a problem

1. A resident or administrator opens **New Ticket** at `/tickets/new`. Enter a title (up to 200 characters), a description including the location (up to 5,000 characters), an active category and a priority. The priorities are Low, Medium, High and Critical.
2. Optionally add up to three PNG, JPEG, GIF or WebP images, each at most 5 MB. Select **Create Ticket** and keep the ticket number.
3. HelpDesk opens the ticket and chooses the active staff member who handles that category and has the fewest open and in-progress tickets combined. The lowest staff ID breaks a tie. If nobody qualifies, the ticket stays unassigned.
4. The assignee or an administrator can change the status. Anyone with access can add a comment of up to 2,000 characters until closure. The oldest comment appears first.

| Current status | Allowed next status | When to use it |
| --- | --- | --- |
| Open | In progress | Start work. |
| In progress | Resolved or Open | Report a fix or return the ticket to the queue. |
| Resolved | Closed or In progress | Finish the request or reopen it if the fix did not hold. |
| Closed | None | Closure is final. Comments and reassignment stop here. |

If someone else has already changed the status, review the latest state before trying again. A resident can describe a failed fix in a comment while the ticket is still resolved.

### Reassign or correct a ticket

An administrator can assign any active staff member before closure, even outside their usual categories. Editing the category, title, description or priority at `/tickets/{id}/edit` preserves the current assignee and status. Check the assignment separately after recategorizing a ticket.

Deactivating a staff member blocks new sign-ins and redistributes their open and in-progress tickets using the same workload rule. Work without an eligible replacement becomes unassigned. Resolved and closed tickets retain the original assignment.

## Ask the assistant

Open `/assistant` and ask a question of up to 2,000 characters. For example, ask “When is the swimming pool open?” The assistant lists the document sections supplied to the model. The conversation keeps the latest 40 turns in the session. Starting a new conversation or signing out clears it.

Residents and administrators can also describe a problem, such as “The kitchen tap in flat A-101 drips even when closed.” Review the proposed title, description, category and priority. **Create ticket** submits the draft. Use the resulting ticket link to follow the work. Use the New Ticket form if you need to attach images or the assistant is unavailable.

## Read the dashboard

Administrators can open `/admin/analytics` and select 7, 30 (default) or 90 days ending today. For example, `/admin/analytics?days=7` shows the past week including today.

- **Current totals** count all tickets by status, priority and category. Staff workload counts open and in-progress assignments now.
- **Daily activity** counts creation and the latest resolution within the selected period. Reopening removes the earlier resolution from the chart. Closing preserves it.
- **Average resolution time** measures creation to the latest resolution, overall and by priority. A dash means there were no matching resolutions. Staff figures credit the current assignee.

See the [developer guide](development.md) for email delivery, time zones, AI providers and the ticket tools available to external clients.
