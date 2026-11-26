-- Assignee groups (docs/plan-processes.md, "Assigning to a group"): an issue can wait in the
-- queue of a group, whose members may take it. With an assignee as well, that person has taken
-- it and can release it back to the queue. Deleting a group clears it on its issues; the
-- application writes the history entry first.

alter table issue add column assignee_group_id bigint references user_group (id) on delete set null;

create index issue_assignee_group_idx on issue (assignee_group_id) where assignee_group_id is not null;
