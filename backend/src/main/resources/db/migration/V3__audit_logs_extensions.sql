-- Alter audit_logs to include old/new value capture and correlation request IDs
ALTER TABLE audit_logs ADD COLUMN old_value TEXT;
ALTER TABLE audit_logs ADD COLUMN new_value TEXT;
ALTER TABLE audit_logs ADD COLUMN request_id VARCHAR(50);

-- Create index for request correlation lookups
CREATE INDEX idx_audit_logs_request_id ON audit_logs(request_id);
