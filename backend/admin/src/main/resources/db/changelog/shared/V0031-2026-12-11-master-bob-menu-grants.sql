--liquibase formatted sql
--changeset zeng-alt:master-bob-menu-grants-2026-12-11 context:@dev

MERGE INTO main_user_role AS target
USING (
    SELECT account.user_id, role.role_id, account.tenant_by
    FROM main_user account
    JOIN main_role role ON role.tenant_by = account.tenant_by AND role.code = 'USER'
    WHERE account.tenant_by = 'master' AND account.username = 'bob'
      AND account.is_enabled = TRUE AND account.is_deleted = FALSE
      AND role.is_enabled = TRUE AND role.is_deleted = FALSE
) AS grant_row
ON target.user_id = grant_row.user_id AND target.role_id = grant_row.role_id
WHEN MATCHED AND target.tenant_by = grant_row.tenant_by AND target.is_deleted = TRUE THEN
    UPDATE SET is_deleted = FALSE, last_modified_by = 'system', last_modified_date = CURRENT_TIMESTAMP
WHEN NOT MATCHED THEN
    INSERT (user_role_id, user_id, role_id, tenant_by, is_deleted, created_by, created_date)
    VALUES (20261211003101, grant_row.user_id, grant_row.role_id, grant_row.tenant_by, FALSE, 'system', CURRENT_TIMESTAMP);

MERGE INTO main_role_permission AS target
USING (
    SELECT role.role_id, menu.permission_id, role.tenant_by,
           CASE menu.code WHEN 'SysMgt' THEN 20261211003102 ELSE 20261211003103 END AS grant_id
    FROM main_role role
    JOIN main_permission menu ON menu.tenant_by = role.tenant_by
    WHERE role.tenant_by = 'master' AND role.code = 'USER'
      AND role.is_enabled = TRUE AND role.is_deleted = FALSE
      AND menu.resource_type = 'MENU' AND menu.service_id = '' AND menu.code IN ('SysMgt', 'UserMgt')
      AND menu.is_enabled = TRUE AND menu.is_deleted = FALSE
) AS grant_row
ON target.role_id = grant_row.role_id AND target.permission_id = grant_row.permission_id
WHEN MATCHED AND target.tenant_by = grant_row.tenant_by AND target.is_deleted = TRUE THEN
    UPDATE SET is_deleted = FALSE, last_modified_by = 'system', last_modified_date = CURRENT_TIMESTAMP
WHEN NOT MATCHED THEN
    INSERT (role_permission_id, role_id, permission_id, tenant_by, is_deleted, created_by, created_date)
    VALUES (grant_row.grant_id, grant_row.role_id, grant_row.permission_id, grant_row.tenant_by, FALSE,
            'system', CURRENT_TIMESTAMP);

--changeset zeng-alt:master-user-list-grant-2026-12-11 context:@dev

MERGE INTO main_role_permission AS target
USING (
    SELECT role.role_id, permission.permission_id, role.tenant_by
    FROM main_role role
    JOIN main_permission permission ON permission.tenant_by = role.tenant_by
    WHERE role.tenant_by = 'master' AND role.code = 'USER'
      AND role.is_enabled = TRUE AND role.is_deleted = FALSE
      AND permission.resource_type = 'HTTP' AND permission.service_id = ''
      AND permission.code = 'GET:/v1/user' AND permission.method = 'GET' AND permission.path = '/v1/user'
      AND permission.is_enabled = TRUE AND permission.is_deleted = FALSE
) AS grant_row
ON target.role_id = grant_row.role_id AND target.permission_id = grant_row.permission_id
WHEN MATCHED AND target.tenant_by = grant_row.tenant_by AND target.is_deleted = TRUE THEN
    UPDATE SET is_deleted = FALSE, last_modified_by = 'system', last_modified_date = CURRENT_TIMESTAMP
WHEN NOT MATCHED THEN
    INSERT (role_permission_id, role_id, permission_id, tenant_by, is_deleted, created_by, created_date)
    VALUES (20261211003104, grant_row.role_id, grant_row.permission_id, grant_row.tenant_by, FALSE,
            'system', CURRENT_TIMESTAMP);
