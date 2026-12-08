package com.medgrid.billing.exception;

public class InsuranceRejectedException extends RuntimeException {

    private final String code;

    public InsuranceRejectedException(String code, String message) {
        super(code + ": " + message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}