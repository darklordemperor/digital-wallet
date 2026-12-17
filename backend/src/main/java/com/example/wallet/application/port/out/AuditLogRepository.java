package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.AuditLog;

public interface AuditLogRepository {

    void insert(AuditLog auditLog);
}
