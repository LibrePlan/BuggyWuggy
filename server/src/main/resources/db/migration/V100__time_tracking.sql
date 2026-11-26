-- Time tracking and project budgets (docs/plan-time-tracking.md).
-- Release 2.0 numbers its migrations from V100 (docs/plan-release-2.0.md).

-- Project permission Budget manager --------------------------------------------

alter table permission_grant drop constraint permission_grant_permission_ck;
alter table permission_grant add constraint permission_grant_permission_ck check (permission in (
    'BROWSE_PROJECT', 'CREATE_ISSUE', 'EDIT_ISSUE', 'DELETE_ISSUE', 'ASSIGN_ISSUE',
    'ASSIGNABLE_USER', 'TRANSITION_ISSUE', 'ADD_COMMENT', 'EDIT_ALL_COMMENTS',
    'EDIT_OWN_COMMENTS', 'DELETE_ALL_COMMENTS', 'DELETE_OWN_COMMENTS', 'CREATE_ATTACHMENT',
    'DELETE_ALL_ATTACHMENTS', 'DELETE_OWN_ATTACHMENTS', 'LINK_ISSUE', 'MANAGE_WATCHERS',
    'ADMINISTER_PROJECT', 'MANAGE_BUDGET'));

-- Granted to the project role Administrators in every permission scheme.
insert into permission_grant (permission_scheme_id, permission, holder_type, holder_ref)
select ps.id, 'MANAGE_BUDGET', 'PROJECT_ROLE', r.id
from permission_scheme ps
cross join project_role r
where r.name = 'Administrators'
on conflict do nothing;

-- Budget and settings per project ------------------------------------------------

create table project_budget (
    project_id    bigint        primary key references project (id) on delete cascade,
    amount        numeric(14,2) check (amount >= 0),  -- null = no budget
    time_required boolean       not null default false,
    updated_by    bigint        references user_account (id) on delete set null,
    updated_at    timestamptz   not null
);

create table project_cost_rate (
    project_id  bigint        not null references project (id) on delete cascade,
    user_id     bigint        not null references user_account (id) on delete cascade,
    hourly_rate numeric(12,2) not null check (hourly_rate >= 0),
    updated_by  bigint        references user_account (id) on delete set null,
    updated_at  timestamptz   not null,
    primary key (project_id, user_id)
);

-- Time entries: the time of one comment -------------------------------------------

create table time_entry (
    id          bigint        generated always as identity primary key,
    comment_id  bigint        not null unique references comment (id) on delete cascade,
    issue_id    bigint        not null references issue (id) on delete cascade,
    -- The project where the time was spent: stays the same when the issue moves.
    project_id  bigint        not null references project (id) on delete cascade,
    user_id     bigint        references user_account (id) on delete set null,
    minutes     integer       not null check (minutes between 0 and 59940),
    hourly_rate numeric(12,2),  -- null = no rate when the time was booked
    cost        numeric(14,2),  -- round(minutes * hourly_rate / 60, 2); null without a rate
    created_at  timestamptz   not null,
    updated_at  timestamptz   not null,
    constraint time_entry_cost_ck check ((hourly_rate is null) = (cost is null))
);
create index time_entry_project_idx on time_entry (project_id);
create index time_entry_issue_idx on time_entry (issue_id);
