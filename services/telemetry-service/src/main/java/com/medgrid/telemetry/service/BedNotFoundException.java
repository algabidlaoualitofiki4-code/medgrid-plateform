package com.medgrid.telemetry.service;

public class BedNotFoundException extends RuntimeException {

  public BedNotFoundException(String bedId) {
    super("Bed not found: " + bedId);
  }
}
