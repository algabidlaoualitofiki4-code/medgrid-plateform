package com.medgrid.simulator.view;

public record IngestBatchReport(
    long generatedCount,
    long sentCount,
    long receivedCount,
    long persistedCount,
    long rejectedCount,
    boolean succeeded,
    String detail) {}
