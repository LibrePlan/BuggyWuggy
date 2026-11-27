-- Process templates (docs/plan-process-templates.md): every step of a definition gets a key,
-- unique in its definition, which the YAML export and import use for dependencies and to
-- compare versions; and the installation's own templates (the shipped ones are files in the jar).

alter table process_definition_step add column key text;

-- Keys for existing steps from their summaries: lower case letters and digits joined by "-".
-- A summary that gives no key at all becomes "step"; the second and later steps with the same
-- key in a definition get their id appended, which no other key can have.
with base as (
    select id, definition_id,
           coalesce(nullif(trim(both '-' from left(trim(both '-' from regexp_replace(lower(summary), '[^a-z0-9]+', '-', 'g')), 40)), ''),
                    'step') as key
    from process_definition_step
), numbered as (
    select id, key, row_number() over (partition by definition_id, key order by id) as n from base
)
update process_definition_step s
set key = case when numbered.n = 1 then numbered.key else trim(both '-' from left(numbered.key, 30)) || '-' || s.id end
from numbered where numbered.id = s.id;

alter table process_definition_step alter column key set not null;
alter table process_definition_step add constraint process_definition_step_key_ck
    check (key ~ '^[a-z0-9]+(-[a-z0-9]+)*$' and length(key) <= 50);
alter table process_definition_step add constraint process_definition_step_key_uq unique (definition_id, key);

-- The installation's own process templates. content: the YAML, checked before it is stored.
-- language: the language the template is written in (no foreign key: a template stays when a
-- mail language is deleted, and is then shown to users of that language only).
create table process_template (
    id          bigint generated always as identity primary key,
    name        text        not null,
    language    text        not null,
    description text,
    content     text        not null,
    created_by  bigint      references user_account (id) on delete set null,
    created_at  timestamptz not null,
    updated_by  bigint      references user_account (id) on delete set null,
    updated_at  timestamptz not null,
    constraint process_template_language_ck check (language ~ '^[a-z]{2,3}(-[a-z0-9]{2,8})?$')
);

create unique index process_template_name_uq on process_template (lower(name), language);
