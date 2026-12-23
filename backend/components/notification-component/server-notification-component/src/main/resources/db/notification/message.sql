-- liquibase formatted sql
-- changeset zeng-alt:20261223-notification-message
CREATE TABLE IF NOT EXISTS notification_message (
    id bigint PRIMARY KEY,
    tenant_by varchar(64) NOT NULL,
    recipient varchar(255),
    subject varchar(255),
    content varchar(4000),
    category varchar(32),
    reference_id varchar(255),
    target_path varchar(1024),
    dedup_key varchar(255),
    sent_at timestamp,
    read_at timestamp,
    created_by varchar(255),
    created_date timestamp,
    last_modified_by varchar(255),
    last_modified_date timestamp
);
CREATE INDEX IF NOT EXISTS ix_notification_message_0 ON notification_message (tenant_by, recipient, sent_at);
CREATE INDEX IF NOT EXISTS ix_notification_message_1 ON notification_message (tenant_by, dedup_key, category, recipient);
CREATE SEQUENCE IF NOT EXISTS notification_message_id_seq START WITH 1;
