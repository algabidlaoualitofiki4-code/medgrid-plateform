package com.medgrid.admission.outbox;

public final class AdmissionEventType {
  public static final String ADMISSION_STARTED = "admission.started";
  public static final String BED_RESERVED = "admission.bed_reserved";
  public static final String BED_RELEASED = "admission.bed_released";
  public static final String ADMISSION_CONFIRMED = "admission.confirmed";
  public static final String ADMISSION_REJECTED = "admission.rejected";
  public static final String ADMISSION_PENDING_INSURANCE = "admission.pending_insurance";
  public static final String ADMISSION_CLOTUREE = "admission.cloturee";
  private AdmissionEventType() {}
}
