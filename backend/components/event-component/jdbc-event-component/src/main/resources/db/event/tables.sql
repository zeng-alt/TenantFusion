CREATE TABLE ${eventSchema}.event_publication (
    id UUID PRIMARY KEY,
    completion_date TIMESTAMP WITH TIME ZONE,
    event_type ${largeTextType} NOT NULL,
    listener_id VARCHAR(255) NOT NULL,
    publication_date TIMESTAMP WITH TIME ZONE NOT NULL,
    serialized_event ${largeTextType} NOT NULL,
    completion_attempts INTEGER DEFAULT 0 NOT NULL,
    last_resubmission_date TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) DEFAULT 'PUBLISHED' NOT NULL
);
CREATE INDEX idx_publication_status_date ON ${eventSchema}.event_publication (status, publication_date, id);

CREATE TABLE ${eventSchema}.${outboxPrefix}outbox_record (
    id VARCHAR(255) PRIMARY KEY,
    status VARCHAR(20) NOT NULL,
    record_key VARCHAR(255) NOT NULL,
    record_type VARCHAR(255) NOT NULL,
    payload ${largeTextType} NOT NULL,
    context ${largeTextType},
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    failure_count INT NOT NULL,
    failure_reason VARCHAR(1000),
    next_retry_at TIMESTAMP WITH TIME ZONE NOT NULL,
    partition_no INTEGER NOT NULL,
    handler_id VARCHAR(1000) NOT NULL
);
CREATE INDEX ${outboxPrefix}idx_record_partition_status_retry
    ON ${eventSchema}.${outboxPrefix}outbox_record (partition_no, status, next_retry_at);
CREATE INDEX ${outboxPrefix}idx_record_key_created
    ON ${eventSchema}.${outboxPrefix}outbox_record (record_key, created_at);
CREATE INDEX ${outboxPrefix}idx_record_status_created
    ON ${eventSchema}.${outboxPrefix}outbox_record (status, created_at, id);

CREATE TABLE ${eventSchema}.${outboxPrefix}outbox_instance (
    instance_id VARCHAR(255) PRIMARY KEY,
    hostname VARCHAR(255) NOT NULL,
    port INTEGER NOT NULL,
    status VARCHAR(50) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    last_heartbeat TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX ${outboxPrefix}idx_instance_status_heartbeat
    ON ${eventSchema}.${outboxPrefix}outbox_instance (status, last_heartbeat);
CREATE TABLE ${eventSchema}.${outboxPrefix}outbox_partition (
    partition_number INTEGER PRIMARY KEY,
    instance_id VARCHAR(255),
    version BIGINT DEFAULT 0 NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX ${outboxPrefix}idx_partition_instance
    ON ${eventSchema}.${outboxPrefix}outbox_partition (instance_id);
