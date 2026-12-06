package com.medgrid.admission.exception;

public class DuplicatePatientException extends RuntimeException {

  public DuplicatePatientException(String medicalRecordNumber) {
    super("Patient with MRN " + medicalRecordNumber + " already exists");
  }
}
