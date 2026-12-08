package com.medgrid.simulator.model;

public record IngestResult(
    long sentCount, long receivedCount, long persistedCount, long rejectedCount, String error) {

  public boolean succeeded() {
    return error == null || error.isBlank();
  }

  public static IngestResult failed(long sentCount, String detail) {
    return new IngestResult(sentCount, 0, 0, 0, detail);
  }
}
