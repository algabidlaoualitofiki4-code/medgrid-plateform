package com.medgrid.admission.soap;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/**
 * SOAP request body sent to insurance-service (Member 4) to verify a patient's mutual coverage for
 * an admission.
 *
 * <p>Namespace must match the WSDL Member 4 exposes; adjust here once confirmed.
 */
@XmlRootElement(name = "InsuranceCheckRequest", namespace = "http://medgrid.com/insurance")
@XmlAccessorType(XmlAccessType.FIELD)
public class InsuranceCheckRequest {

  @XmlElement(name = "admissionId", namespace = "http://medgrid.com/insurance")
  private String admissionId;

  @XmlElement(name = "mutualNumber", namespace = "http://medgrid.com/insurance")
  private String mutualNumber;

  @XmlElement(name = "mutualCode", namespace = "http://medgrid.com/insurance")
  private String mutualCode;

  public InsuranceCheckRequest() {}

  public InsuranceCheckRequest(String admissionId, String mutualNumber, String mutualCode) {
    this.admissionId = admissionId;
    this.mutualNumber = mutualNumber;
    this.mutualCode = mutualCode;
  }

  public String getAdmissionId() {
    return admissionId;
  }

  public void setAdmissionId(String admissionId) {
    this.admissionId = admissionId;
  }

  public String getMutualNumber() {
    return mutualNumber;
  }

  public void setMutualNumber(String mutualNumber) {
    this.mutualNumber = mutualNumber;
  }

  public String getMutualCode() {
    return mutualCode;
  }

  public void setMutualCode(String mutualCode) {
    this.mutualCode = mutualCode;
  }
}
