package com.example.wallet.audit.application.usecase;

import com.example.wallet.audit.application.port.out.AuditArchiveRepository.Sealed;
import com.example.wallet.audit.application.port.out.AuditChainHasher;
import com.example.wallet.audit.domain.model.ArchivedMonth;
import java.security.MessageDigest;
import org.springframework.stereotype.Component;

/** Signs what the database says about an archive, with the key of the audit chain. */
@Component
class ArchiveSeals {

    private final AuditChainHasher hasher;

    ArchiveSeals(AuditChainHasher hasher) {
        this.hasher = hasher;
    }

    byte[] seal(ArchivedMonth month) {
        return hasher.hash(null, month.canonical());
    }

    boolean isValid(Sealed sealed) {
        return MessageDigest.isEqual(seal(sealed.month()), sealed.seal());
    }
}
