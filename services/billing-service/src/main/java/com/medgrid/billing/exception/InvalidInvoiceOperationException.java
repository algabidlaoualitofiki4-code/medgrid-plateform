package com.medgrid.billing.exception;

public class InvalidInvoiceOperationException extends RuntimeException {
    public InvalidInvoiceOperationException(String message) {
        super(message);
    }
}