package com.example.wallet.recipient.application.port.out;

import com.example.wallet.recipient.domain.model.PaymentAlias;
import com.example.wallet.recipient.domain.model.RecipientRef;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentAliasRepository {

    /**
     * @throws com.example.wallet.recipient.domain.exception.AliasAlreadyLinkedException if any wallet already
     * has it
     */
    PaymentAlias insert(UUID walletId, RecipientRef ref);

    List<PaymentAlias> findByWallet(UUID walletId);

    int countByWallet(UUID walletId);

    Optional<PaymentAlias> findByRef(RecipientRef ref);

    boolean delete(UUID walletId, UUID aliasId);
}
