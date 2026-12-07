package com.medgrid.admission.soap;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;

/**
 * SOAP response body returned by insurance-service (Member 4).
 *
 * <p>status values: - COVERED : mutual covers the admission -> admission ADMIS - NOT_COVERED :
 * mutual does not cover -> admission REJETE - PENDING : rights cannot be decided yet ->
 * EN_ATTENTE_MUTUELLE
 */
@XmlRootElement(name = "InsuranceCheckResponse", namespace = "http://medgrid.com/insurance")
@XmlAccessorType(XmlAccessType.FIELD)
public class InsuranceCheckResponse {

  @XmlElement(name = "admissionId", namespace = "http://medgrid.com/insurance")
  private String admissionId;

  @XmlElement(name = "status", namespace = "http://medgrid.com/insurance")
  private String status;

  @XmlElement(name = "message", namespace = "http://medgrid.com/insurance")
  private String message;

  public InsuranceCheckResponse() {}

  public String getAdmissionId() {
    return admissionId;
  }

  public void setAdmissionId(String admissionId) {
    this.admissionId = admissionId;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message;
  }
}
