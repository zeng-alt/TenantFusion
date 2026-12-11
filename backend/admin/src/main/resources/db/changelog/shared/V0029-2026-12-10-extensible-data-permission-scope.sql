-- liquibase formatted sql
-- changeset zeng-alt:extensible-data-permission-scope-2026-12-10
-- H2 / PostgreSQL 旧版 CHECK 的名称由数据库生成，替换列以移除枚举约束。
ALTER TABLE main_data_permission ADD COLUMN scope_code VARCHAR(64);
UPDATE main_data_permission SET scope_code = scope_type;
ALTER TABLE main_data_permission ALTER COLUMN scope_code SET NOT NULL;
ALTER TABLE main_data_permission DROP COLUMN scope_type;
ALTER TABLE main_data_permission RENAME COLUMN scope_code TO scope_type;
