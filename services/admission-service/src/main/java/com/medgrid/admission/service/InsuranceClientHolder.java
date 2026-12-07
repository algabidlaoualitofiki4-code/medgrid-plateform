package com.medgrid.admission.service;

import com.medgrid.admission.soap.InsuranceClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Tiny holder so AdmissionService can call InsuranceClient.checkCoverage without changing its
 * constructor signature (keeps the diff minimal across PR #5 -> PR #6).
 */
@Component
public final class InsuranceClientHolder {
  public static InsuranceClient BEAN;

  @Autowired
  public InsuranceClientHolder(InsuranceClient client) {
    BEAN = client;
  }
}
