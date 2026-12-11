-- liquibase formatted sql
-- changeset zeng-alt:abac-policy-execution-order-2026-12-11
ALTER TABLE main_policy_rule ADD COLUMN execution_order INTEGER;

UPDATE main_policy_rule AS rule
SET execution_order = (
    SELECT ranked.position
    FROM (
        SELECT policy_rule_id, ROW_NUMBER() OVER (
            PARTITION BY tenant_by, permission_id, COALESCE(is_pre_auth, FALSE)
            ORDER BY policy_rule_id
        ) AS position
        FROM main_policy_rule
        WHERE is_deleted = FALSE
    ) AS ranked
    WHERE ranked.policy_rule_id = rule.policy_rule_id
)
WHERE rule.is_deleted = FALSE;
