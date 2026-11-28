-- The read-only interface for an optional AI server: views of the issue data, functions that
-- apply BuggyWuggy's permission rules, tickets and the change feed (tables of V200). An AI server
-- reads only this schema, with an account of its own that an administrator grants it
-- (Administration → AI server shows the statements); no role is made here, because Flyway's
-- account usually may not.
--
-- Repeatable: Flyway runs it again when it changes. It replaces the views and functions but keeps
-- the schema, so the grant on the schema stays; the default privileges of the statements give the
-- new views and functions to the AI server's account again. Views run with the rights of their
-- owner, so that account needs no rights on the tables. Users appear only as ids.
create schema if not exists ai_read;

do $$
declare
    o record;
begin
    for o in select c.relname from pg_class c join pg_namespace n on n.oid = c.relnamespace
             where n.nspname = 'ai_read' and c.relkind = 'v' loop
        execute format('drop view if exists ai_read.%I cascade', o.relname);
    end loop;
    for o in select p.oid::regprocedure as f from pg_proc p join pg_namespace n on n.oid = p.pronamespace
             where n.nspname = 'ai_read' loop
        execute format('drop function if exists %s cascade', o.f);
    end loop;
end $$;

create view ai_read.project as
select p.id, p.key, p.name, p.archived, p.ai_excluded
from project p;

-- Without the stubs that stay behind when an issue moves to another project.
create view ai_read.issue as
select i.id, i.project_id, i.number, p.key || '-' || i.number as issue_key, t.name as type, s.name as status,
       s.category as status_category, r.name as resolution, coalesce(r.successful, false) as resolution_successful,
       pr.name as priority, i.parent_id, i.reporter_id, i.assignee_id, i.restricted, i.summary, i.description,
       i.created_at, i.updated_at, i.resolved_at
from issue i
join project p on p.id = i.project_id
join issue_type t on t.id = i.issue_type_id
join status s on s.id = i.status_id
left join resolution r on r.id = i.resolution_id
left join priority pr on pr.id = i.priority_id
where i.moved_to_id is null;

-- visibility: always null for now; restricted comments may come later (an AI server indexes
-- only comments with null).
create view ai_read.comment as
select c.id, c.issue_id, c.author_id, c.body, c.created_at, c.updated_at, c.external, null::text as visibility
from comment c;

create view ai_read.issue_label as
select l.issue_id, l.label from issue_label l;

create view ai_read.issue_component as
select ic.issue_id, c.name as component from issue_component ic join component c on c.id = ic.component_id;

create view ai_read.issue_version as
select iv.issue_id, v.name as version, iv.kind from issue_version iv join project_version v on v.id = iv.version_id;

create view ai_read.issue_link as
select l.source_issue_id, l.target_issue_id, t.name as link_type, t.outward_description as outward,
       t.inward_description as inward
from issue_link l join issue_link_type t on t.id = l.link_type_id;

create view ai_read.ticket as
select t.token_hash, t.purpose, t.subject_hash, t.user_id, t.expires_at
from ai_ticket t where t.expires_at > now();

create function ai_read.interface_version() returns int
    language sql immutable as $$ select 1 $$;

-- The identity of this database (V201): another one means another index.
create function ai_read.instance_id() returns text
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select instance::text from ai_instance
$$;

-- active: may log in (not inactive, not a placeholder). use_ai, administer: global permissions,
-- which BuggyWuggy grants to groups; a system administrator has all of them
-- (BuggyWuggyUserDetailsService.authoritiesOf).
create function ai_read.has_global(p_user bigint, p_permission text) returns boolean
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select exists (select 1 from user_account u where u.id = p_user and u.active and not u.placeholder
                   and (u.system_admin or exists (
                       select 1 from global_permission_grant g join group_membership m on m.group_id = g.group_id
                       where g.permission = p_permission and m.user_id = u.id)))
$$;

create function ai_read.user_access(p_user bigint)
    returns table (active boolean, use_ai boolean, administer boolean)
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select exists (select 1 from user_account u where u.id = p_user and u.active and not u.placeholder),
           ai_read.has_global(p_user, 'USE_AI'),
           ai_read.has_global(p_user, 'ADMINISTER')
$$;

-- The projects in which a grant of the permission applies to the user: the same condition as
-- ProjectPermissionService.GRANT_APPLIES_TO_USER. Keep them equal (AiReadIntegrationTest).
create function ai_read.projects_with(p_user bigint, p_permission text) returns setof bigint
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select p.id from project p
    where exists (select 1 from user_account u where u.id = p_user and u.active and not u.placeholder)
      and exists (select 1 from permission_grant pg
                  where pg.permission_scheme_id = p.permission_scheme_id
                    and pg.permission = p_permission
                    and (pg.holder_type in ('ANYONE_LOGGED_IN', 'ANONYMOUS')
                         or (pg.holder_type = 'USER' and pg.holder_ref = p_user)
                         or (pg.holder_type = 'PROJECT_LEAD' and p.lead_id = p_user)
                         or (pg.holder_type = 'GROUP'
                             and pg.holder_ref in (select m.group_id from group_membership m where m.user_id = p_user))
                         or (pg.holder_type = 'PROJECT_ROLE' and exists (
                               select 1 from project_role_actor a
                               where a.project_id = p.id
                                 and a.project_role_id = pg.holder_ref
                                 and (a.user_id = p_user
                                      or a.group_id in (select m.group_id from group_membership m
                                                        where m.user_id = p_user))))))
$$;

create function ai_read.browsable_projects(p_user bigint) returns setof bigint
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select ai_read.projects_with(p_user, 'BROWSE_PROJECT')
$$;

-- The given issues the user may see: in a browsable project, and not restricted, or restricted
-- and the user is the assignee, in the assignee group, a viewer, or has View restricted issues
-- in the project (IssueVisibility).
create function ai_read.visible_issues(p_user bigint, p_issue_ids bigint[]) returns setof bigint
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select i.id from issue i
    where i.id = any(p_issue_ids)
      and i.project_id in (select ai_read.browsable_projects(p_user))
      and (not i.restricted
           or i.project_id in (select ai_read.projects_with(p_user, 'VIEW_RESTRICTED_ISSUES'))
           or i.assignee_id = p_user
           or i.assignee_group_id in (select m.group_id from group_membership m where m.user_id = p_user)
           or exists (select 1 from issue_viewer v where v.issue_id = i.id
                      and (v.user_id = p_user
                           or v.group_id in (select m.group_id from group_membership m where m.user_id = p_user))))
$$;

create function ai_read.visible_comments(p_user bigint, p_comment_ids bigint[]) returns setof bigint
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select c.id from comment c
    where c.id = any(p_comment_ids)
      and c.issue_id in (select ai_read.visible_issues(p_user, array(
              select distinct c2.issue_id from comment c2 where c2.id = any(p_comment_ids))))
$$;

-- For the license: active users who may use the AI.
create function ai_read.ai_user_count() returns bigint
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select count(*) from user_account u where ai_read.has_global(u.id, 'USE_AI')
$$;

-- The horizon: every transaction below it has ended, so its changes are final. A reader starts
-- its cursor at (horizon, 0) before a full load, and moves it there when it has read everything.
create function ai_read.changes_horizon() returns bigint
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select pg_snapshot_xmin(pg_current_snapshot())::text::bigint
$$;

-- The changes after the cursor (p_xid, p_seq), below the horizon, in (xid, seq) order. Read the
-- horizon and the changes in one repeatable-read transaction, so both see the same snapshot.
create function ai_read.changes_after(p_xid bigint, p_seq bigint, p_max int)
    returns table (xid bigint, seq bigint, kind text, issue_id bigint, project_id bigint, at timestamptz)
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select c.xid::text::bigint, c.seq, c.kind, c.issue_id, c.project_id, c.at from integration_change c
    where (c.xid, c.seq) > (p_xid::text::xid8, p_seq) and c.xid < pg_snapshot_xmin(pg_current_snapshot())
    order by c.xid, c.seq limit p_max
$$;

-- The highest xid of removed changes (0: none removed). A reader whose cursor xid is not above it
-- may have missed changes and rebuilds its index.
create function ai_read.changes_pruned_until() returns bigint
    language sql stable security definer set search_path = ${flyway:defaultSchema}, pg_temp as $$
    select coalesce((select max_xid::text::bigint from integration_change_pruned), 0)
$$;

revoke all on schema ai_read from public;
revoke execute on all functions in schema ai_read from public;
