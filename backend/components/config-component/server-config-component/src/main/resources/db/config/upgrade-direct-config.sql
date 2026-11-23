-- Saving configuration now takes effect immediately; deleted entries remain deleted.
UPDATE sys_config_info SET status = 'active' WHERE status IS NULL OR status <> 'deleted';
ALTER TABLE sys_config_info ALTER COLUMN status SET DEFAULT 'active';
DROP TABLE IF EXISTS sys_config_history;
DROP TABLE IF EXISTS sys_config_release;
