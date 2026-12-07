package com.medgrid.admission.soap;

/** Thin static delegate used by AdmissionService to call the SOAP client. */
public final class InsuranceClientRef {
  private InsuranceClientRef() {}

  public static InsuranceCheckResponse check(InsuranceClient client, InsuranceCheckRequest req) {
    return client.checkCoverage(req);
  }
}
