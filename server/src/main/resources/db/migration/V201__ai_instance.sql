-- The identity of this database for an AI server: made anew in every new database (also one
-- loaded from a dump of another), so an AI server notices that its index and its cursor in the
-- change feed belong to another database, and loads everything again. Not in a backup: a restore
-- makes a new one (RestoreService.afterLoad), as it is other data.
create table ai_instance (
    id         int  primary key default 1 check (id = 1),
    instance   uuid not null default gen_random_uuid()
);
insert into ai_instance default values;
