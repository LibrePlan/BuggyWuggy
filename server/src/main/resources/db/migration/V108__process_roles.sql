-- A project role as who does a process step (docs/plan-process-roles.md). The role is resolved
-- to a user or group of the project when the process starts (or the step is added), as the
-- other kinds are; process_step keeps the role only to show why someone got the step.

alter table process_definition_step
    add column assignee_role_id bigint references project_role (id) on delete restrict;

alter table process_definition_step drop constraint process_definition_step_kind_ck;
alter table process_definition_step add constraint process_definition_step_kind_ck
    check (assignee_kind in ('USER', 'GROUP', 'INITIATOR', 'CHOSEN_AT_START', 'ROLE'));
alter table process_definition_step add constraint process_definition_step_role_ck
    check ((assignee_kind = 'ROLE') = (assignee_role_id is not null));

-- Deleting a role looks up the steps that use it.
create index process_definition_step_role_idx on process_definition_step (assignee_role_id)
    where assignee_role_id is not null;

alter table process_step
    add column planned_role_id bigint references project_role (id) on delete set null;

create index process_step_planned_role_idx on process_step (planned_role_id)
    where planned_role_id is not null;
