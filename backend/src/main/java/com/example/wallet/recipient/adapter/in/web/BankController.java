package com.example.wallet.recipient.adapter.in.web;

import com.example.wallet.recipient.application.port.out.BankCatalog;
import com.example.wallet.recipient.domain.model.Bank;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/banks")
@Tag(name = "Banks", description = "Supported Thai banks for paying by account number")
public class BankController {

    private final BankCatalog bankCatalog;

    public BankController(BankCatalog bankCatalog) {
        this.bankCatalog = bankCatalog;
    }

    @GetMapping
    @Operation(summary = "List supported banks with their account-number lengths")
    public List<Bank> list() {
        return bankCatalog.all();
    }
}
