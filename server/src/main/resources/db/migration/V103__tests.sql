-- Tests (docs/plan-test-runs.md): test cases with steps per project, and test runs as issues of
-- type Test with their own copy of the steps.

-- The issue type Test, after Feature; only when no type named "test" exists (as V19).
update issue_type set position = position + 1
where position > (select position from issue_type where lower(name) = 'feature')
  and not exists (select 1 from issue_type where lower(name) = 'test');

insert into issue_type (name, description, icon, hierarchy_level, position)
select 'Test', 'A run of a test case: its steps, each passed, failed or not run.', 'test', 0,
       coalesce((select position from issue_type where lower(name) = 'feature'), 0) + 1
where not exists (select 1 from issue_type where lower(name) = 'test');

-- The project permission Test creator.
alter table permission_grant drop constraint permission_grant_permission_ck;
alter table permission_grant add constraint permission_grant_permission_ck check (permission in (
    'BROWSE_PROJECT', 'CREATE_ISSUE', 'EDIT_ISSUE', 'DELETE_ISSUE', 'ASSIGN_ISSUE',
    'ASSIGNABLE_USER', 'TRANSITION_ISSUE', 'ADD_COMMENT', 'EDIT_ALL_COMMENTS',
    'EDIT_OWN_COMMENTS', 'DELETE_ALL_COMMENTS', 'DELETE_OWN_COMMENTS', 'CREATE_ATTACHMENT',
    'DELETE_ALL_ATTACHMENTS', 'DELETE_OWN_ATTACHMENTS', 'LINK_ISSUE', 'MANAGE_WATCHERS',
    'ADMINISTER_PROJECT', 'MANAGE_BUDGET', 'VIEW_RESTRICTED_ISSUES', 'MANAGE_TESTS'));

insert into permission_grant (permission_scheme_id, permission, holder_type, holder_ref)
select ps.id, 'MANAGE_TESTS', 'PROJECT_ROLE', r.id
from permission_scheme ps
cross join project_role r
where r.name = 'Administrators'
on conflict do nothing;

create table test_case (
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

create unique index test_case_name_uq on test_case (project_id, lower(name));

create table test_case_step (
    id              bigint generated always as identity primary key,
    test_case_id    bigint not null references test_case (id) on delete cascade,
    position        int not null,
    action          text not null,
    expected_result text,
    constraint test_case_step_position_uq unique (test_case_id, position)
);

create table issue_test_run (
    issue_id       bigint primary key references issue (id) on delete cascade,
    test_case_id   bigint references test_case (id) on delete set null,
    test_case_name text not null,
    auto_resolve   boolean not null default false,
    outcome        text,
    completed_at   timestamptz,
    constraint issue_test_run_outcome_ck check (outcome in ('PASSED', 'FAILED')),
    constraint issue_test_run_complete_ck check ((outcome is null) = (completed_at is null))
);

create index issue_test_run_case_idx on issue_test_run (test_case_id);

-- result: TestStepResult; widen the check constraint when a state is added.
create table issue_test_step (
    id              bigint generated always as identity primary key,
    issue_id        bigint not null references issue_test_run (issue_id) on delete cascade,
    position        int not null,
    action          text not null,
    expected_result text,
    result          text not null default 'NOT_RUN',
    note            text,
    result_by       bigint references user_account (id) on delete set null,
    result_at       timestamptz,
    constraint issue_test_step_result_ck check (result in ('NOT_RUN', 'PASSED', 'FAILED')),
    constraint issue_test_step_position_uq unique (issue_id, position)
);
