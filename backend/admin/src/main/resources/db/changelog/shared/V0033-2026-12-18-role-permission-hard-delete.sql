-- liquibase formatted sql
-- changeset zeng-alt:20261218-role-permission-hard-delete
-- 原实体只读取 is_deleted = FALSE 的授权，移除列前清理其余记录，防止撤销的授权重新生效。
DELETE FROM main_role_permission WHERE is_deleted IS NOT FALSE;
ALTER TABLE main_role_permission DROP COLUMN is_deleted;
