-- Custom statuses per project, set on the project board (docs/plan-board-statuses.md; GitHub PR #1
-- by Richard Klein Leugemors).
-- Existing statuses and workflow schemes remain shared until a project adds a custom status.
alter table status add column project_id bigint references project (id) on delete cascade;
drop index status_name_uk;
create unique index status_name_uk on status (project_id, lower(name)) nulls not distinct;

-- Removing a project-owned status also removes its workflow memberships and transitions.
alter table workflow_status drop constraint workflow_status_status_id_fkey;
alter table workflow_status add foreign key (status_id) references status (id) on delete cascade;

alter table workflow_scheme add column project_id bigint unique references project (id) on delete cascade;
alter table workflow add column project_id bigint references project (id) on delete cascade;

-- The scheme and its workflows are deleted together when the owning project is deleted.
alter table workflow_scheme_entry drop constraint workflow_scheme_entry_workflow_id_fkey;
alter table workflow_scheme_entry add foreign key (workflow_id) references workflow (id) on delete cascade;
