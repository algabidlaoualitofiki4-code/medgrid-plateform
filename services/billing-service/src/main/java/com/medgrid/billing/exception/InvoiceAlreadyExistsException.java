package com.medgrid.billing.exception;

import java.util.UUID;

public class InvoiceAlreadyExistsException extends RuntimeException {
    public InvoiceAlreadyExistsException(UUID admissionId) {
        super("An invoice already exists for admission " + admissionId);
    }
}