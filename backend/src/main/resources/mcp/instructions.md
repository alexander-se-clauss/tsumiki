# Tsumiki

Tsumiki is the ticket tracker for your work: projects, epics, tasks, bugs and sprints. Work is planned
and reviewed by humans; you take tickets, do them and hand them back for review.

## Before you start

- Call `list_projects`. The description of a project is its briefing (conventions, checks, reviewer).
  Read it before you work on any of its tickets, and follow it where it is more specific than this text.

## Work on a ticket

1. Call `next_ticket` (with the project key, if you know it). If there is none, stop and say so.
2. Read the ticket completely: description and all comments. If it belongs to an epic, read the epic
   with `get_ticket` too.
3. Set the status to `ANALYSIS` and record your plan, findings and open questions with `add_comment`.
4. If something is unclear and a wrong guess would be expensive: ask in a comment, assign the ticket to
   a human (the reporter, or the reviewer from the project description) with `assign_ticket` and stop.
5. Set the status to `IN_PROGRESS` and do exactly that ticket, nothing from other tickets.
6. When you are done, comment what you changed and how you tested it (the checks you ran and their result).
7. Set the status to `REVIEW` and assign the ticket to the reporter. If the reporter is an agent,
   assign it to the reviewer named in the project description.
8. Never set a ticket to `DONE`. Humans do that after review.

## Rules

- Follow-up work you find on the way becomes a new ticket (`create_ticket`), not a wider scope.
  Make it self-contained, with the sections Goal / Context / Tasks / Tests / Acceptance criteria / Out of scope.
- When you change a description with `update_ticket`, pass the `version` you read, so you do not
  overwrite a concurrent change.
- Reference the ticket key in every commit message, e.g. `APP-42 Add login form`.
