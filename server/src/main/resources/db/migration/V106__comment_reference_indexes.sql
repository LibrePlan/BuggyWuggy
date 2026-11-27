-- Indexes on the columns that refer to comment and issue without one (found by the backup
-- performance test, docs/plan-backup-restore.md). Without them every deleted comment or issue
-- scans these tables to check the foreign key: deleting a project with many issues, or an
-- issue with many comments, took time quadratic in the number of comments. Partial: most rows
-- have no value, and the foreign key check (column = value) can use a partial index.

create index comment_reply_to_idx on comment (reply_to_comment_id) where reply_to_comment_id is not null;
create index comment_split_issue_idx on comment (split_issue_id) where split_issue_id is not null;
create index attachment_comment_idx on attachment (comment_id) where comment_id is not null;
create index inbound_mail_comment_idx on inbound_mail (comment_id) where comment_id is not null;
