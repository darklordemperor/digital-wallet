package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.ReconciliationReport;
import java.util.List;

public interface ReconciliationRepository {

    long countWallets();

    long countMismatches();

    List<ReconciliationReport.Mismatch> findMismatches(int limit);
}
