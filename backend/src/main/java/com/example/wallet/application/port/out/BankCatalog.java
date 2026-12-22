package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.Bank;
import java.util.List;
import java.util.Optional;

public interface BankCatalog {

    List<Bank> all();

    Optional<Bank> find(String code);
}
