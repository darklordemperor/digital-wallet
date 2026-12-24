package com.example.wallet.recipient.application.port.out;

import com.example.wallet.recipient.domain.model.Bank;
import java.util.List;
import java.util.Optional;

public interface BankCatalog {

    List<Bank> all();

    Optional<Bank> find(String code);
}
