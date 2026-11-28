-- The data behind the read-only interface for an optional AI server: tickets, a change feed and
-- the project setting. The interface itself, the schema ai_read, is db/ai-read/R__ai_read.sql:
-- it is not data, so a restore (which migrates a backup in a schema of its own) leaves it out.

-- Projects whose issues an AI server must never use as a source (such as training projects).
alter table project add column ai_excluded boolean not null default false;

-- Who may use the AI: everyone, until an administrator changes it.
alter table global_permission_grant drop constraint global_permission_grant_permission_ck;
alter table global_permission_grant add constraint global_permission_grant_permission_ck
    check (permission in ('ADMINISTER', 'CREATE_PROJECT', 'BROWSE_USERS', 'USE_AI'));
insert into global_permission_grant (permission, group_id)
select 'USE_AI', g.id from user_group g where g.name = 'users'
on conflict do nothing;

-- One-time tickets: BuggyWuggy writes one per question, for the user of the session; the AI
-- server reads the user from it. Only the SHA-256 of the token is stored.
create table ai_ticket (
    id           bigint      generated always as identity primary key,
    token_hash   bytea       not null unique,
    purpose      text        not null check (purpose in ('ASK', 'DRAFT', 'FEEDBACK', 'ADMIN')),
    subject_hash bytea       not null,
    user_id      bigint      not null references user_account (id) on delete cascade,
    created_at   timestamptz not null default now(),
    expires_at   timestamptz not null
);
create index ai_ticket_expires_idx on ai_ticket (expires_at);

-- What changed, for the AI server's index. Written by triggers, so no write path is missed. A
-- reader follows (xid, seq), not seq alone: a transaction can take a lower seq and commit after
-- one with a higher seq. Rows of transactions below the snapshot's xmin are final, so a cursor
-- below it never skips a row (ai_read.changes_after). RESET: all data was replaced (a restore),
-- so a reader rebuilds its index. Not in a backup.
create table integration_change (
    seq        bigint      generated always as identity primary key,
    xid        xid8        not null default pg_current_xact_id(),
    kind       text        not null check (kind in ('CHANGED', 'DELETED', 'PROJECT_CHANGED', 'PROJECT_DELETED', 'RESET')),
    issue_id   bigint,
    project_id bigint,
    at         timestamptz not null default now()
);
create index integration_change_at_idx on integration_change (at);
create index integration_change_xid_idx on integration_change (xid, seq);

-- The highest xid of the changes removed by AiReadCleanup: a reader whose cursor is not above it
-- may have missed changes, and rebuilds its index. One row.
create table integration_change_pruned (
    id      int  primary key default 1 check (id = 1),
    max_xid xid8 not null
);

create function integration_change_issue() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        insert into integration_change (kind, issue_id, project_id) values ('DELETED', old.id, old.project_id);
        return old;
    end if;
    insert into integration_change (kind, issue_id, project_id) values ('CHANGED', new.id, new.project_id);
    return new;
end $$;

-- For the tables that hang under an issue: the issue changed (unless it is being deleted too).
create function integration_change_issue_part() returns trigger language plpgsql as $$
begin
    if tg_op in ('UPDATE', 'DELETE') then
        insert into integration_change (kind, issue_id, project_id)
        select 'CHANGED', i.id, i.project_id from issue i where i.id = old.issue_id;
    end if;
    if tg_op = 'INSERT' or (tg_op = 'UPDATE' and old.issue_id <> new.issue_id) then
        insert into integration_change (kind, issue_id, project_id)
        select 'CHANGED', i.id, i.project_id from issue i where i.id = new.issue_id;
    end if;
    return null;
end $$;

create function integration_change_link() returns trigger language plpgsql as $$
begin
    if tg_op in ('UPDATE', 'DELETE') then
        insert into integration_change (kind, issue_id, project_id)
        select 'CHANGED', i.id, i.project_id from issue i where i.id in (old.source_issue_id, old.target_issue_id);
    end if;
    if tg_op in ('INSERT', 'UPDATE') then
        insert into integration_change (kind, issue_id, project_id)
        select 'CHANGED', i.id, i.project_id from issue i where i.id in (new.source_issue_id, new.target_issue_id);
    end if;
    return null;
end $$;

create function integration_change_project() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        insert into integration_change (kind, project_id) values ('PROJECT_DELETED', old.id);
        return old;
    end if;
    if old.key is distinct from new.key or old.name is distinct from new.name
            or old.archived is distinct from new.archived or old.ai_excluded is distinct from new.ai_excluded then
        insert into integration_change (kind, project_id) values ('PROJECT_CHANGED', new.id);
    end if;
    return new;
end $$;

create trigger issue_integration_change after insert or update or delete on issue
    for each row execute function integration_change_issue();
create trigger comment_integration_change after insert or update or delete on comment
    for each row execute function integration_change_issue_part();
create trigger issue_label_integration_change after insert or update or delete on issue_label
    for each row execute function integration_change_issue_part();
create trigger issue_component_integration_change after insert or update or delete on issue_component
    for each row execute function integration_change_issue_part();
create trigger issue_version_integration_change after insert or update or delete on issue_version
    for each row execute function integration_change_issue_part();
create trigger issue_link_integration_change after insert or update or delete on issue_link
    for each row execute function integration_change_link();
create trigger project_integration_change after update or delete on project
    for each row execute function integration_change_project();
