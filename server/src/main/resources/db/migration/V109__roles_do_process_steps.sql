-- Testers, Process owners and Budget managers do process steps (docs/plan-process-roles.md,
-- decision 6): in the default permission scheme they may be assigned issues and move them
-- through the workflow, so a step given to such a role goes to its members, who can finish it.
-- Other schemes are left as their administrators made them.

insert into permission_grant (permission_scheme_id, permission, holder_type, holder_ref)
select ps.id, g.permission, 'PROJECT_ROLE', r.id
from permission_scheme ps
cross join (values ('Testers',         'ASSIGNABLE_USER'),
                   ('Testers',         'TRANSITION_ISSUE'),
                   ('Process owners',  'ASSIGNABLE_USER'),
                   ('Process owners',  'TRANSITION_ISSUE'),
                   ('Budget managers', 'ASSIGNABLE_USER'),
                   ('Budget managers', 'TRANSITION_ISSUE'))
     as g (role, permission)
join project_role r on lower(r.name) = lower(g.role)
where ps.is_default
on conflict do nothing;
