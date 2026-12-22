package com.example.wallet.domain.exception;

public class TransferReversalException extends DomainException {

    public TransferReversalException(String code, String message) {
        super(code, message);
    }

    public static TransferReversalException recipientBalanceTooLow() {
        return new TransferReversalException(
                "REVERSAL_INSUFFICIENT_BALANCE",
                "The recipient no longer holds enough balance to reverse this transfer.");
    }
}
