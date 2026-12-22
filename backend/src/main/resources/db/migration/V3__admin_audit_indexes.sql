-- Phase 3 admin audit view: newest-first browsing filtered by action or by entity id.
-- (V1 already has idx_audit_logs_created_at for the unfiltered list; idx_audit_logs_entity leads with
--  entity_type, so it cannot serve a filter on entity_id alone.)
CREATE INDEX idx_audit_logs_action_created_at ON audit_logs (action, created_at DESC);
CREATE INDEX idx_audit_logs_entity_id_created_at ON audit_logs (entity_id, created_at DESC);
