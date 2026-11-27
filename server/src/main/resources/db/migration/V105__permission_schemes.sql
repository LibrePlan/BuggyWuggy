-- Rights management (docs/plan-permissions.md): permission schemes and project roles are
-- edited in Administration. Who changed a scheme or a role last, and four roles for the
-- permissions of 2.0 that people often need without administering a project.

alter table permission_scheme add column updated_at timestamptz;
alter table permission_scheme add column updated_by bigint references user_account (id) on delete set null;
alter table project_role add column updated_at timestamptz;
alter table project_role add column updated_by bigint references user_account (id) on delete set null;

-- Roles for one permission each, unless a role with the name exists already. They start
-- empty: project administrators put people in them under People and roles.
insert into project_role (name, description)
select r.name, r.description
from (values ('Budget managers', 'Sees costs and sets the budget and cost rates of the project.'),
             ('Testers',         'Writes test cases and runs tests.'),
             ('Auditors',        'Sees every restricted issue of the project.'),
             ('Process owners',  'Describes the processes of the project and starts them.'))
     as r (name, description)
where not exists (select 1 from project_role p where lower(p.name) = lower(r.name));

-- What these roles may do, in every permission scheme.
insert into permission_grant (permission_scheme_id, permission, holder_type, holder_ref)
select ps.id, g.permission, 'PROJECT_ROLE', r.id
from permission_scheme ps
cross join (values ('Budget managers', 'BROWSE_PROJECT'),
                   ('Budget managers', 'MANAGE_BUDGET'),
                   ('Testers',         'BROWSE_PROJECT'),
                   ('Testers',         'CREATE_ISSUE'),
                   ('Testers',         'ADD_COMMENT'),
                   ('Testers',         'EDIT_OWN_COMMENTS'),
                   ('Testers',         'CREATE_ATTACHMENT'),
                   ('Testers',         'MANAGE_TESTS'),
                   ('Auditors',        'BROWSE_PROJECT'),
                   ('Auditors',        'VIEW_RESTRICTED_ISSUES'),
                   ('Process owners',  'BROWSE_PROJECT'),
                   ('Process owners',  'CREATE_ISSUE'),
                   ('Process owners',  'ADD_COMMENT'),
                   ('Process owners',  'EDIT_OWN_COMMENTS'),
                   ('Process owners',  'MANAGE_PROCESSES'))
     as g (role, permission)
join project_role r on lower(r.name) = lower(g.role)
on conflict do nothing;
