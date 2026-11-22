--liquibase formatted sql

--changeset zeng:tenant-managed-datasources
CREATE TABLE main_tenant_datasource (
    source_id VARCHAR(64) PRIMARY KEY,
    source_name VARCHAR(128) NOT NULL,
    db_type VARCHAR(8) NOT NULL,
    jdbc_url VARCHAR(2048) NOT NULL,
    username VARCHAR(255) NOT NULL DEFAULT '',
    password_cipher TEXT NOT NULL DEFAULT '',
    password_set BOOLEAN NOT NULL DEFAULT FALSE,
    origin VARCHAR(16) NOT NULL,
    config_key VARCHAR(64),
    default_database VARCHAR(255) NOT NULL,
    revision VARCHAR(32) NOT NULL,
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_by VARCHAR(255),
    created_date TIMESTAMP,
    last_modified_by VARCHAR(255),
    last_modified_date TIMESTAMP
);

ALTER TABLE main_tenant ADD COLUMN source_id VARCHAR(64);
ALTER TABLE main_tenant ADD COLUMN database_name VARCHAR(255);
CREATE INDEX idx_main_tenant_source ON main_tenant(source_id, is_deleted);
CREATE INDEX idx_main_tenant_runtime_source ON main_tenant(datasource_key);
