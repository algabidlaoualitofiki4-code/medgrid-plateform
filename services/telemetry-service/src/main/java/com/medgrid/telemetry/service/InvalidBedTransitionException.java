package com.medgrid.telemetry.service;

public class InvalidBedTransitionException extends RuntimeException {

  public InvalidBedTransitionException(String detail) {
    super(detail);
  }
}
