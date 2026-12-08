package com.medgrid.telemetry.service;

public class BedConflictException extends RuntimeException {

  public BedConflictException(String detail) {
    super(detail);
  }
}
