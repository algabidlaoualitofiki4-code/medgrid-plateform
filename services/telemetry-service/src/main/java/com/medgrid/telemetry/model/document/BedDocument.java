package com.medgrid.telemetry.model.document;

import com.medgrid.telemetry.model.BedStatus;
import com.medgrid.telemetry.model.ClinicalSeverity;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("beds")
public class BedDocument {

  @Id private String bedId;

  private String unitId;
  private BedStatus status;
  private ClinicalSeverity severity;
  private String admissionId;
  private String patientId;
  private Instant updatedAt;

  @Version private Long version;

  public BedDocument() {}

  public BedDocument(String bedId, String unitId, BedStatus status) {
    this.bedId = bedId;
    this.unitId = unitId;
    this.status = status;
    this.severity = ClinicalSeverity.NORMAL;
    this.updatedAt = Instant.now();
  }

  public BedDocument(String bedId, String unitId, BedStatus status, ClinicalSeverity severity) {
    this(bedId, unitId, status);
    this.severity = severity;
  }

  public String getBedId() {
    return bedId;
  }

  public void setBedId(String bedId) {
    this.bedId = bedId;
  }

  public String getUnitId() {
    return unitId;
  }

  public void setUnitId(String unitId) {
    this.unitId = unitId;
  }

  public BedStatus getStatus() {
    return status;
  }

  public void setStatus(BedStatus status) {
    this.status = status;
  }

  public ClinicalSeverity getSeverity() {
    return severity;
  }

  public void setSeverity(ClinicalSeverity severity) {
    this.severity = severity;
  }

  public String getAdmissionId() {
    return admissionId;
  }

  public void setAdmissionId(String admissionId) {
    this.admissionId = admissionId;
  }

  public String getPatientId() {
    return patientId;
  }

  public void setPatientId(String patientId) {
    this.patientId = patientId;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }

  public Long getVersion() {
    return version;
  }

  public void setVersion(Long version) {
    this.version = version;
  }
}
