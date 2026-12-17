-- liquibase formatted sql
-- changeset zeng-alt:20261215-data-resources
-- 同一租户、服务、资源复用一条定义及其现有角色授权，保留其他旧定义供核对。
CREATE LOCAL TEMPORARY TABLE tf_resource_methods_v32 AS
SELECT permission_id, tenant_by, is_enabled,
       COALESCE(MIN(CASE WHEN code = resource_code THEN permission_id END) OVER resource_group,
                MIN(permission_id) OVER resource_group) AS target_id,
       COUNT(*) OVER resource_group AS method_count
FROM main_permission
WHERE resource_type = 'DATA' AND is_deleted = FALSE AND resource_code IS NOT NULL AND resource_code <> ''
WINDOW resource_group AS (PARTITION BY tenant_by, service_id, resource_code);

-- 仅当每个入口都有相同且有效的角色授权、范围和部门集合时沿用。
-- 部门表以规则和部门为联合主键，因此每个部门都必须出现 method_count 次。
CREATE LOCAL TEMPORARY TABLE tf_resource_rules_v32 AS
SELECT m.target_id,
       COALESCE(MIN(CASE WHEN m.permission_id = m.target_id THEN r.data_permission_id END),
                MIN(r.data_permission_id)) AS rule_id,
       COUNT(DISTINCT r.permission_id) = MAX(m.method_count)
           AND COUNT(DISTINCT r.data_permission_id) = MAX(m.method_count)
           AND COUNT(DISTINCT r.scope_type) = 1
           AND COUNT(d.dept_id) = COUNT(DISTINCT d.dept_id) * MAX(m.method_count)
           AND MIN(CASE WHEN m.is_enabled AND r.is_enabled AND g.permission_id IS NOT NULL THEN 1 ELSE 0 END) = 1
           AS keep_enabled
FROM tf_resource_methods_v32 m
JOIN main_data_permission r ON r.permission_id = m.permission_id AND r.tenant_by = m.tenant_by
LEFT JOIN main_data_permission_department d ON d.data_permission_id = r.data_permission_id
LEFT JOIN main_role a ON a.tenant_by = r.tenant_by AND a.code = r.role_code AND a.is_deleted = FALSE
LEFT JOIN main_role_permission g ON g.tenant_by = r.tenant_by AND g.role_id = a.role_id
    AND g.permission_id = m.permission_id AND g.is_deleted = FALSE
GROUP BY m.target_id, r.role_code;

-- 不合并冲突范围。保留一个停用的代表规则，管理员复核并保存时重新授权。
UPDATE main_data_permission r
SET is_enabled = FALSE
WHERE EXISTS (SELECT 1 FROM tf_resource_methods_v32 m
              WHERE m.permission_id = r.permission_id AND m.tenant_by = r.tenant_by)
  AND NOT EXISTS (SELECT 1 FROM tf_resource_rules_v32 u WHERE u.rule_id = r.data_permission_id AND u.keep_enabled);

UPDATE main_data_permission r
SET permission_id = (SELECT u.target_id FROM tf_resource_rules_v32 u WHERE u.rule_id = r.data_permission_id)
WHERE EXISTS (SELECT 1 FROM tf_resource_rules_v32 u WHERE u.rule_id = r.data_permission_id AND r.permission_id <> u.target_id);

UPDATE main_permission SET is_enabled = FALSE
WHERE permission_id IN (SELECT permission_id FROM tf_resource_methods_v32 WHERE permission_id <> target_id);

UPDATE main_permission SET code = resource_code
WHERE permission_id IN (SELECT target_id FROM tf_resource_methods_v32);

DROP TABLE tf_resource_rules_v32;
DROP TABLE tf_resource_methods_v32;
