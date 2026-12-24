package com.example.wallet.audit.adapter.out.persistence;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAuditLogRepository implements AuditTrail {

    private final JdbcClient jdbcClient;

    public JdbcAuditLogRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void record(AuditLog auditLog) {
        jdbcClient
                .sql("""
                        INSERT INTO audit.audit_logs
                            (actor_user_id, action, entity_type, entity_id, request_id, metadata)
                        VALUES (:actorUserId, :action, :entityType, :entityId, :requestId, CAST(:metadata AS jsonb))
                        """)
                .param("actorUserId", auditLog.actorUserId())
                .param("action", auditLog.action())
                .param("entityType", auditLog.entityType())
                .param("entityId", auditLog.entityId())
                .param("requestId", auditLog.requestId())
                .param("metadata", auditLog.metadataJson() != null ? auditLog.metadataJson() : "{}")
                .update();
    }
}
