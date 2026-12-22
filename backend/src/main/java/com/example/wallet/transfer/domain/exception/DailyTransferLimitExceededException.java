package com.example.wallet.transfer.domain.exception;

import com.example.wallet.shared.domain.exception.DomainException;
import java.math.BigDecimal;

public class DailyTransferLimitExceededException extends DomainException {

    public DailyTransferLimitExceededException(BigDecimal limit, BigDecimal remaining) {
        super(
                "DAILY_LIMIT_EXCEEDED",
                "Daily transfer limit of " + limit.toPlainString() + " THB exceeded; remaining today: "
                        + remaining.toPlainString() + " THB.");
    }
}
