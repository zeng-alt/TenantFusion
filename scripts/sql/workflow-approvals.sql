-- 工作流业务库。按实际的租户路由选择对应库、Schema 和物理表名。
-- 适用于 PostgreSQL 和 H2。重复执行保留所有已存在的流程与审批记录。

CREATE TABLE IF NOT EXISTS wf_approval_log (
    id bigint PRIMARY KEY,
    tenant_by varchar(64) NOT NULL,
    process_instance_id varchar(255),
    process_definition_name varchar(255),
    process_definition_key varchar(255),
    business_key varchar(255),
    initiator varchar(255),
    task_id varchar(255),
    task_name varchar(255),
    actor varchar(255),
    action varchar(32),
    target varchar(255),
    comment varchar(2000),
    occurred_at timestamp,
    created_by varchar(255),
    created_date timestamp,
    last_modified_by varchar(255),
    last_modified_date timestamp
);
CREATE INDEX IF NOT EXISTS ix_wf_approval_log_0 ON wf_approval_log (tenant_by, process_instance_id, occurred_at);
CREATE INDEX IF NOT EXISTS ix_wf_approval_log_1 ON wf_approval_log (tenant_by, actor, action, occurred_at);
CREATE INDEX IF NOT EXISTS ix_wf_approval_log_2 ON wf_approval_log (tenant_by, target, action, occurred_at);
CREATE INDEX IF NOT EXISTS ix_wf_approval_log_3 ON wf_approval_log (tenant_by, task_id, action);

CREATE TABLE IF NOT EXISTS wf_assignment (
    id bigint PRIMARY KEY,
    tenant_by varchar(64) NOT NULL,
    kind varchar(24),
    principal varchar(255),
    substitute varchar(255),
    starts_at timestamp,
    ends_at timestamp,
    created_by varchar(255),
    created_date timestamp,
    last_modified_by varchar(255),
    last_modified_date timestamp
);
CREATE UNIQUE INDEX IF NOT EXISTS ix_wf_assignment_0 ON wf_assignment (tenant_by, kind, principal);

-- 站内信由 admin 引入的 notification-component 管理。

CREATE TABLE IF NOT EXISTS wf_start_draft (
    id bigint PRIMARY KEY,
    tenant_by varchar(64) NOT NULL,
    creator varchar(255),
    title varchar(255),
    payload varchar(1000000),
    saved_at timestamp,
    created_by varchar(255),
    created_date timestamp,
    last_modified_by varchar(255),
    last_modified_date timestamp
);
CREATE INDEX IF NOT EXISTS ix_wf_start_draft_0 ON wf_start_draft (tenant_by, creator, saved_at);
