package com.medgrid.billing.exception;

public class InsuranceUnavailableException extends RuntimeException {
    public InsuranceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}