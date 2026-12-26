package com.example.wallet.audit.adapter.out.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "wallet.audit-archive.s3")
record AuditArchiveProperties(
        @DefaultValue("http://localhost:7070") String endpoint,
        @DefaultValue("us-east-1") String region,
        @DefaultValue("wallet-archive") String bucket,
        @DefaultValue("") String accessKey,
        @DefaultValue("") String secretKey) {

    /** Never print the key. */
    @Override
    public String toString() {
        return "AuditArchiveProperties[endpoint=" + endpoint + ", bucket=" + bucket + "]";
    }
}
