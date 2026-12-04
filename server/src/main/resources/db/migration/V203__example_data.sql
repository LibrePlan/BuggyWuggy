-- The example projects and people that BuggyWuggy made (docs/plan-example-data.md), so that
-- they can be removed again. No foreign keys: a project or user removed by hand leaves a row
-- that is ignored.
create table example_data (
    kind       text        not null,
    ref_id     bigint      not null,
    language   text        not null,
    created_at timestamptz not null,
    constraint example_data_kind_ck check (kind in ('PROJECT', 'USER')),
    constraint example_data_pk primary key (kind, ref_id)
);
