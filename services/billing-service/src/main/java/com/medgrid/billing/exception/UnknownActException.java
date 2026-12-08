package com.medgrid.billing.exception;

import java.util.Collection;

public class UnknownActException extends RuntimeException {
    public UnknownActException(Collection<String> codes) {
        super("Unknown or inactive act code(s): " + String.join(", ", codes));
    }
}