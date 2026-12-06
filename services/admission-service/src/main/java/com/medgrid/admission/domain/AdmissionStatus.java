package com.medgrid.admission.domain;

public enum AdmissionStatus {
  EN_ATTENTE, // Waiting
  EN_COURS, // In progress
  EN_ATTENTE_MUTUELLE, // Waiting for insurance
  ADMIS, // Admitted
  REJETE, // Rejected
  ANNULE // Cancelled
}
