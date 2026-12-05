-- Migrating a whole server, project by project (docs/plan-server-import.md).

-- One source server. The token is kept encrypted (key "import") while it is used, and deleted
-- after 24 hours without use and when the migration is finished.
create table import_migration (
    id               bigint generated always as identity primary key,
    kind             text        not null,
    url              text        not null,
    base_url         text        not null,
    name             text        not null,
    version          text,
    -- False when the server is read without a token (anonymous access).
    with_token       boolean     not null,
    token_encrypted  bytea,
    token_used_at    timestamptz,
    create_projects  boolean     not null default true,
    issue_type_id    bigint      references issue_type (id) on delete set null,
    -- The mapping of the migration as JSON: label -> rule, source user id -> user id.
    labels           text        not null default '{}',
    users            text        not null default '{}',
    match_usernames  boolean     not null default true,
    status           text        not null default 'ACTIVE',
    created_by       bigint      references user_account (id) on delete set null,
    created_at       timestamptz not null,
    finished_at      timestamptz,
    constraint import_migration_status_ck check (status in ('ACTIVE', 'FINISHED'))
);

-- One project of the source server, with where it goes.
create table import_migration_project (
    id                bigint generated always as identity primary key,
    migration_id      bigint      not null references import_migration (id) on delete cascade,
    path              text        not null,
    name              text        not null,
    description       text,
    html_url          text,
    source_private    boolean     not null,
    has_issues        boolean     not null,
    open_issues       int         not null default -1,
    position          int         not null,
    listed_at         timestamptz not null,
    -- No longer in the list of the server.
    gone              boolean     not null default false,
    target_project_id bigint      references project (id) on delete set null,
    new_key           text,
    new_name          text,
    -- A project created on import: only the people of the project get access.
    restricted        boolean     not null,
    -- The migration made target_project_id (so access follows "restricted").
    project_created   boolean     not null default false,
    skipped           boolean     not null default false,
    queued_at         timestamptz,
    queued_by         bigint      references user_account (id) on delete set null,
    constraint import_migration_project_uk unique (migration_id, path)
);

alter table import_job
    add column migration_project_id bigint references import_migration_project (id) on delete set null;
-- The last "Update references" of a migration.
alter table import_migration
    add column relink_job_id bigint references import_job (id) on delete set null;
create index import_job_migration_project_idx on import_job (migration_project_id)
    where migration_project_id is not null;

-- Links and dependencies to issues that were not imported (yet): made by "Update references"
-- once the other issue is there.
create table import_pending_link (
    id               bigint generated always as identity primary key,
    import_source_id bigint      not null references import_source (id) on delete cascade,
    issue_id         bigint      not null references issue (id) on delete cascade,
    -- BLOCKED_BY: the other issue blocks this one; LINK: a link of link_type.
    kind             text        not null,
    link_type        text,
    other_path       text,
    other_number     bigint      not null,
    author_id        bigint      references user_account (id) on delete set null,
    at               timestamptz not null,
    constraint import_pending_link_kind_ck check (kind in ('BLOCKED_BY', 'LINK')),
    constraint import_pending_link_uk unique nulls not distinct (issue_id, kind, link_type, other_path, other_number)
);
