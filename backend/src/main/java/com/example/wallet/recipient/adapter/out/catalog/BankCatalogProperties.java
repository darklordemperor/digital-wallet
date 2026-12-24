package com.example.wallet.recipient.adapter.out.catalog;

import com.example.wallet.recipient.application.port.out.BankCatalog;
import com.example.wallet.recipient.domain.model.Bank;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Supported banks and their account-number lengths, from {@code wallet.banks} in application.yml. Kept in config so
 * a length can be corrected without a code change.
 */
@ConfigurationProperties(prefix = "wallet")
public record BankCatalogProperties(List<Bank> banks) implements BankCatalog {

    public BankCatalogProperties {
        banks = banks == null ? List.of() : List.copyOf(banks);
        for (Bank bank : banks) {
            if (bank.code() == null || !bank.code().matches("\\d{3}")) {
                throw new IllegalStateException("wallet.banks[].code must be three digits: " + bank.code());
            }
            if (bank.accountLengths().isEmpty()
                    || bank.accountLengths().stream().anyMatch(length -> length < 6 || length > 20)) {
                throw new IllegalStateException("wallet.banks[" + bank.code() + "].account-lengths must be 6..20");
            }
        }
        if (banks.stream().map(Bank::code).distinct().count() != banks.size()) {
            throw new IllegalStateException("wallet.banks[].code must be unique");
        }
    }

    @Override
    public List<Bank> all() {
        return banks;
    }

    @Override
    public Optional<Bank> find(String code) {
        return Optional.ofNullable(byCode().get(code));
    }

    private Map<String, Bank> byCode() {
        return banks.stream().collect(Collectors.toMap(Bank::code, Function.identity()));
    }
}
