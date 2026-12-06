-- Reports as PDF and ODT (docs/plan-reports.md): what is on every page. One row; the logo is in
-- the database, so it is in every backup without the attachment storage.
create table report_branding (
    id           smallint    primary key default 1,
    organisation text,
    logo         bytea,
    logo_type    text,
    logo_width   integer,
    logo_height  integer,
    -- true: the BuggyWuggy logo of the server (report/default-logo.png) instead of logo; a
    -- new installation starts with it, and an update of BuggyWuggy brings its newer version.
    logo_default boolean     not null default true,
    -- AUTO: Letter for the United States and Canada (by the browser's language), else A4.
    paper        text        not null default 'AUTO',
    updated_by   bigint      references user_account (id) on delete set null,
    updated_at   timestamptz,
    constraint report_branding_one_row check (id = 1),
    constraint report_branding_paper_ck check (paper in ('AUTO', 'A4', 'LETTER')),
    constraint report_branding_logo_type_ck check (logo_type is null or logo_type in ('image/png', 'image/jpeg'))
);

insert into report_branding (id, organisation) values (1, 'BuggyWuggy');
