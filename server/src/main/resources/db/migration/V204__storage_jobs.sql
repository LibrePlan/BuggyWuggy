-- Background jobs of Administration → Storage (docs/plan-storage-admin.md): check the
-- attachments, move them between the data directory and S3, remove the old copies.
create table storage_job (
    id                 bigint generated always as identity primary key,
    kind               text        not null,
    source             text        not null,
    target             text,
    status             text        not null,
    verify_checksums   boolean     not null default false,
    total              integer     not null default 0,
    done               integer     not null default 0,
    skipped            integer     not null default 0,
    failed             integer     not null default 0,
    bytes              bigint      not null default 0,
    last_attachment_id bigint      not null default 0,
    cancel_requested   boolean     not null default false,
    message            text,
    started_by         bigint      references user_account (id) on delete set null,
    started_at         timestamptz not null,
    finished_at        timestamptz,
    constraint storage_job_kind_ck check (kind in ('CHECK', 'MOVE', 'REMOVE_OLD')),
    constraint storage_job_status_ck check (status in ('RUNNING', 'DONE', 'FAILED', 'CANCELLED', 'INTERRUPTED'))
);
-- At most one job at a time.
create unique index storage_job_running_uq on storage_job ((true)) where status = 'RUNNING';

-- What a job found wrong with an attachment.
create table storage_job_problem (
    id            bigint generated always as identity primary key,
    job_id        bigint not null references storage_job (id) on delete cascade,
    attachment_id bigint not null references attachment (id) on delete cascade,
    kind          text   not null,
    detail        text,
    constraint storage_job_problem_kind_ck check (kind in ('MISSING', 'SIZE', 'CHECKSUM', 'COPY'))
);
create index storage_job_problem_job_idx on storage_job_problem (job_id);
