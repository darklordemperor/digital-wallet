package com.example.wallet.audit.api;

/** Appends to the audit log. There is no way to change or delete an entry. */
public interface AuditTrail {

    /** Joins the caller's transaction, so the entry is kept only if the audited change is. */
    void record(AuditLog auditLog);
}
