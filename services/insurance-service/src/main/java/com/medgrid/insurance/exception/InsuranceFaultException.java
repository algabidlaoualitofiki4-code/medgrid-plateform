package com.medgrid.insurance.exception;

import com.medgrid.insurance.ws.FaultCodeType;

public class InsuranceFaultException extends RuntimeException {

    private final FaultCodeType code;

    public InsuranceFaultException(FaultCodeType code, String message) {
        super(message);
        this.code = code;
    }

    public FaultCodeType getCode() {
        return code;
    }
}