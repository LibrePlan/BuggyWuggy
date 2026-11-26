-- Processes (docs/plan-processes.md): process definitions with steps per project, and process
-- runs as issues of type Process whose steps are sub-tasks, activated when the steps they wait
-- for are done.

-- The issue type Process, after Test; only when no type named "process" exists (as V19).
update issue_type set position = position + 1
where position > coalesce((select position from issue_type where lower(name) = 'test'),
                          (select position from issue_type where lower(name) = 'feature'))
  and not exists (select 1 from issue_type where lower(name) = 'process');

insert into issue_type (name, description, icon, hierarchy_level, position)
select 'Process', 'A run of a process definition: its steps are sub-tasks for different people.', 'process', 0,
       coalesce((select position from issue_type where lower(name) = 'test'),
                (select position from issue_type where lower(name) = 'feature'), 0) + 1
where not exists (select 1 from issue_type where lower(name) = 'process');

-- The project permission Process creator.
alter table permission_grant drop constraint permission_grant_permission_ck;
alter table permission_grant add constraint permission_grant_permission_ck check (permission in (
    'BROWSE_PROJECT', 'CREATE_ISSUE', 'EDIT_ISSUE', 'DELETE_ISSUE', 'ASSIGN_ISSUE',
    'ASSIGNABLE_USER', 'TRANSITION_ISSUE', 'ADD_COMMENT', 'EDIT_ALL_COMMENTS',
    'EDIT_OWN_COMMENTS', 'DELETE_ALL_COMMENTS', 'DELETE_OWN_COMMENTS', 'CREATE_ATTACHMENT',
    'DELETE_ALL_ATTACHMENTS', 'DELETE_OWN_ATTACHMENTS', 'LINK_ISSUE', 'MANAGE_WATCHERS',
    'ADMINISTER_PROJECT', 'MANAGE_BUDGET', 'VIEW_RESTRICTED_ISSUES', 'MANAGE_TESTS', 'MANAGE_PROCESSES'));

insert into permission_grant (permission_scheme_id, permission, holder_type, holder_ref)
select ps.id, 'MANAGE_PROCESSES', 'PROJECT_ROLE', r.id
from permission_scheme ps
cross join project_role r
where r.name = 'Administrators'
on conflict do nothing;

-- Whether a resolution counts as done (true) or as a rejection, for process steps.
alter table resolution add column successful boolean not null default false;
update resolution set successful = true where lower(name) in ('fixed', 'done');

create table process_definition (
    id           bigint generated always as identity primary key,
    project_id   bigint not null references project (id) on delete cascade,
    name         text not null,
    description  text,
    auto_resolve boolean not null default false,
    archived     boolean not null default false,
    created_by   bigint references user_account (id) on delete set null,
    created_at   timestamptz not null default now(),
    updated_at   timestamptz not null default now()
);

create unique index process_definition_name_uq on process_definition (project_id, lower(name));

-- assignee_kind: USER (assignee_user_id), GROUP (assignee_group_id), INITIATOR or CHOSEN_AT_START.
create table process_definition_step (
    id                bigint generated always as identity primary key,
    definition_id     bigint not null references process_definition (id) on delete cascade,
    position          int not null,
    summary           text not null,
    description       text,
    assignee_kind     text not null,
    assignee_user_id  bigint references user_account (id) on delete set null,
    assignee_group_id bigint references user_group (id) on delete set null,
    hidden            boolean not null default false,
    duration_hours    int,
    test_case_id      bigint references test_case (id) on delete set null,
    constraint process_definition_step_kind_ck
        check (assignee_kind in ('USER', 'GROUP', 'INITIATOR', 'CHOSEN_AT_START')),
    constraint process_definition_step_duration_ck check (duration_hours is null or duration_hours > 0),
    constraint process_definition_step_position_uq unique (definition_id, position)
);

create table process_definition_dependency (
    step_id            bigint not null references process_definition_step (id) on delete cascade,
    depends_on_step_id bigint not null references process_definition_step (id) on delete cascade,
    primary key (step_id, depends_on_step_id),
    constraint process_definition_dependency_self_ck check (step_id <> depends_on_step_id)
);

create table process_run (
    issue_id        bigint primary key references issue (id) on delete cascade,
    definition_id   bigint references process_definition (id) on delete set null,
    definition_name text not null,
    initiator_id    bigint references user_account (id) on delete set null,
    auto_resolve    boolean not null default false,
    state           text not null default 'RUNNING',
    completed_at    timestamptz,
    constraint process_run_state_ck check (state in ('RUNNING', 'ESCALATED', 'COMPLETED', 'STOPPED'))
);

create index process_run_definition_idx on process_run (definition_id);

create table process_step (
    issue_id                  bigint primary key references issue (id) on delete cascade,
    run_issue_id              bigint not null references process_run (issue_id) on delete cascade,
    definition_step_id        bigint references process_definition_step (id) on delete set null,
    position                  int not null,
    planned_assignee_user_id  bigint references user_account (id) on delete set null,
    planned_assignee_group_id bigint references user_group (id) on delete set null,
    hidden                    boolean not null default false,
    duration_hours            int,
    test_case_id              bigint references test_case (id) on delete set null,
    state                     text not null default 'WAITING',
    activated_at              timestamptz,
    due_at                    timestamptz,
    done_at                   timestamptz,
    escalation                text,
    escalated_at              timestamptz,
    constraint process_step_state_ck check (state in ('WAITING', 'ACTIVE', 'DONE', 'SKIPPED', 'ESCALATED')),
    constraint process_step_escalation_ck check (escalation in ('REJECTED', 'TEST_FAILED', 'OVERDUE'))
);

create index process_step_run_idx on process_step (run_issue_id);
-- The deadline job: active steps with a due date that did not escalate yet.
create index process_step_due_idx on process_step (due_at) where state = 'ACTIVE' and escalated_at is null;
-- Search leaves waiting steps out.
create index process_step_waiting_idx on process_step (issue_id) where state = 'WAITING';

create table process_step_dependency (
    step_issue_id       bigint not null references process_step (issue_id) on delete cascade,
    depends_on_issue_id bigint not null references process_step (issue_id) on delete cascade,
    primary key (step_issue_id, depends_on_issue_id)
);

create index process_step_dependency_on_idx on process_step_dependency (depends_on_issue_id);
