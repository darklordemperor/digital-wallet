package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.api.WalletOwners;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Gives the ledger history the name and email of each counterparty. */
@Service
public class WalletOwnersService implements WalletOwners {

    private final UserRepository userRepository;

    public WalletOwnersService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public Map<UUID, WalletOwner> findOwners(Collection<UUID> userIds) {
        return userRepository.findByIds(userIds).stream()
                .collect(Collectors.toMap(User::id, user -> new WalletOwner(user.email(), user.fullName())));
    }
}
