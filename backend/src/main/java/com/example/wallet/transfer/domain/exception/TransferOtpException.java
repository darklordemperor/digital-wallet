package com.example.wallet.transfer.domain.exception;

import com.example.wallet.identity.domain.exception.MfaException;

/** 403 on transfers: the per-transfer one-time code is missing, wrong, or no longer usable. */
public class TransferOtpException extends MfaException {

    public TransferOtpException(String code, String message) {
        super(code, message);
    }

    public static TransferOtpException required() {
        return new TransferOtpException("OTP_REQUIRED", "Enter the one-time code to confirm this transfer.");
    }

    public static TransferOtpException invalid() {
        return new TransferOtpException("OTP_INVALID", "The one-time code is not correct.");
    }

    public static TransferOtpException expired() {
        return new TransferOtpException(
                "OTP_EXPIRED", "The one-time code expired or was used too many times. Request a new code.");
    }
}
