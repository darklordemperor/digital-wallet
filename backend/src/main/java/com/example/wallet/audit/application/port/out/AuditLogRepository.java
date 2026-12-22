package com.example.wallet.audit.application.port.out;

import com.example.wallet.audit.domain.model.AuditLog;

public interface AuditLogRepository {

    void insert(AuditLog auditLog);
}
