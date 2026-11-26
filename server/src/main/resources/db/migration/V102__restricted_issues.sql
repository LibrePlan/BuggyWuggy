-- Restricted issues (docs/plan-processes.md, "Restricted issues"): a restricted issue is visible
-- only to its assignee, the members of its assignee group, its viewers (users and groups) and
-- holders of the project permission View restricted issues. The check is the SQL fragment
-- IssueVisibility.ISSUE_VISIBLE; it starts with "not i.restricted", so ordinary issues cost
-- nothing extra.

alter table permission_grant drop constraint permission_grant_permission_ck;
alter table permission_grant add constraint permission_grant_permission_ck check (permission in (
    'BROWSE_PROJECT', 'CREATE_ISSUE', 'EDIT_ISSUE', 'DELETE_ISSUE', 'ASSIGN_ISSUE',
    'ASSIGNABLE_USER', 'TRANSITION_ISSUE', 'ADD_COMMENT', 'EDIT_ALL_COMMENTS',
    'EDIT_OWN_COMMENTS', 'DELETE_ALL_COMMENTS', 'DELETE_OWN_COMMENTS', 'CREATE_ATTACHMENT',
    'DELETE_ALL_ATTACHMENTS', 'DELETE_OWN_ATTACHMENTS', 'LINK_ISSUE', 'MANAGE_WATCHERS',
    'ADMINISTER_PROJECT', 'MANAGE_BUDGET', 'VIEW_RESTRICTED_ISSUES'));

-- Granted to the project role Administrators in every permission scheme.
insert into permission_grant (permission_scheme_id, permission, holder_type, holder_ref)
select ps.id, 'VIEW_RESTRICTED_ISSUES', 'PROJECT_ROLE', r.id
from permission_scheme ps
cross join project_role r
where r.name = 'Administrators'
on conflict do nothing;

alter table issue add column restricted boolean not null default false;

-- Small: only restricted issues are in it.
create index issue_restricted_idx on issue (project_id) where restricted;

create table issue_viewer (
    id       bigint generated always as identity primary key,
    issue_id bigint not null references issue (id) on delete cascade,
    user_id  bigint references user_account (id) on delete cascade,
    group_id bigint references user_group (id) on delete cascade,
    constraint issue_viewer_one_ck check ((user_id is null) <> (group_id is null))
);

create index issue_viewer_issue_idx on issue_viewer (issue_id);
create unique index issue_viewer_user_uq on issue_viewer (issue_id, user_id) where user_id is not null;
create unique index issue_viewer_group_uq on issue_viewer (issue_id, group_id) where group_id is not null;
create index issue_viewer_user_idx on issue_viewer (user_id) where user_id is not null;
create index issue_viewer_group_idx on issue_viewer (group_id) where group_id is not null;
