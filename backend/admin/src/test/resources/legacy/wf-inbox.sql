-- liquibase formatted sql
-- changeset zeng-alt:20261223-notification-inbox
CREATE TABLE IF NOT EXISTS wf_inbox (
    id bigint PRIMARY KEY,
    tenant_by varchar(64) NOT NULL,
    recipient varchar(255),
    subject varchar(255),
    process_instance_id varchar(255),
    task_id varchar(255),
    category varchar(32),
    sent_at timestamp,
    read_at timestamp,
    created_by varchar(255),
    created_date timestamp,
    last_modified_by varchar(255),
    last_modified_date timestamp
);
CREATE INDEX IF NOT EXISTS ix_wf_inbox_0 ON wf_inbox (tenant_by, recipient, sent_at);
CREATE INDEX IF NOT EXISTS ix_wf_inbox_1 ON wf_inbox (tenant_by, task_id, category, recipient);

CREATE SEQUENCE IF NOT EXISTS wf_inbox_id_seq START WITH 1;
