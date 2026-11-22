-- Upgrade existing installations; configuration is platform scoped.
ALTER TABLE sys_config_info ADD COLUMN IF NOT EXISTS display_name VARCHAR(128);
ALTER TABLE sys_config_info ADD COLUMN IF NOT EXISTS value_type VARCHAR(16) NOT NULL DEFAULT 'STRING';
UPDATE sys_config_info SET display_name = data_id WHERE display_name IS NULL;
UPDATE sys_config_info SET value_type = 'JSON' WHERE format = 'json' AND value_type = 'STRING';
ALTER TABLE sys_config_app DROP COLUMN IF EXISTS tenant_id;
ALTER TABLE sys_config_info DROP COLUMN IF EXISTS tenant_id;
ALTER TABLE sys_config_release DROP COLUMN IF EXISTS tenant_id;
ALTER TABLE sys_config_client_instance DROP COLUMN IF EXISTS tenant_id;
