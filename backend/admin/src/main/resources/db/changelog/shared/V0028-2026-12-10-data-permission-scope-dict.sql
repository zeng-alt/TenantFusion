INSERT INTO main_dict_type
    (dict_type_id, dict_name, dict_code, is_default, tenant_by, created_by, created_date)
SELECT 20261210028000 + ROW_NUMBER() OVER (ORDER BY tenant.tenant_by),
       '数据权限范围', 'data_permission_scope', TRUE, tenant.tenant_by, 'system', CURRENT_TIMESTAMP
FROM (
    SELECT '${tenantName}' AS tenant_by
    UNION
    SELECT tenant_by
    FROM main_permission
    WHERE code = 'DataPermissionMgt' AND resource_type = 'MENU' AND is_deleted = FALSE AND tenant_by IS NOT NULL
) tenant
WHERE NOT EXISTS (
    SELECT 1 FROM main_dict_type existing
    WHERE existing.dict_code = 'data_permission_scope' AND existing.tenant_by = tenant.tenant_by
);

INSERT INTO main_dict_data
    (dict_data_id, dict_sort, dict_label, dict_value, is_default, is_enabled, dict_code, tenant_by, created_by, created_date)
SELECT 20261210028000 + ROW_NUMBER() OVER (ORDER BY dict.tenant_by, scope.sort_order),
       scope.sort_order, scope.dict_label, scope.dict_value, TRUE, TRUE,
       dict.dict_code, dict.tenant_by, 'system', CURRENT_TIMESTAMP
FROM main_dict_type dict
CROSS JOIN (VALUES
    (1, '仅本人', 'SELF'),
    (2, '本部门', 'DEPT'),
    (3, '本部门及下级部门', 'DEPT_TREE'),
    (4, '指定部门', 'DEPT_SET'),
    (5, '当前租户全部数据', 'ALL')
) scope(sort_order, dict_label, dict_value)
WHERE dict.dict_code = 'data_permission_scope'
  AND NOT EXISTS (
      SELECT 1 FROM main_dict_data existing
      WHERE existing.dict_code = dict.dict_code
        AND existing.tenant_by = dict.tenant_by
        AND existing.dict_value = scope.dict_value
  );
