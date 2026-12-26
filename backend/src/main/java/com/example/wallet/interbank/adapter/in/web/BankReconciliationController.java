package com.example.wallet.interbank.adapter.in.web;

import com.example.wallet.interbank.application.usecase.ReconcileOtherBankUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/bank-reconciliation")
@Tag(name = "Admin", description = "Back office (ADMIN role)")
class BankReconciliationController {

    private final ReconcileOtherBankUseCase reconcile;
    private final ZoneId zone;

    BankReconciliationController(
            ReconcileOtherBankUseCase reconcile, @Value("${wallet.transfer.business-zone:Asia/Bangkok}") String zone) {
        this.reconcile = reconcile;
        this.zone = ZoneId.of(zone);
    }

    @PostMapping
    @Operation(summary = "Compare the payments of a day with the list of the other bank (read-only)")
    ReconcileOtherBankUseCase.Report run(@RequestParam LocalDate day) {
        return reconcile.run(
                day.atStartOfDay(zone).toInstant(),
                day.plusDays(1).atStartOfDay(zone).toInstant());
    }
}
