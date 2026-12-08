package com.medgrid.admission.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "admissions")
public class Admission {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "patient_id", nullable = false)
  private Patient patient;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private AdmissionStatus status = AdmissionStatus.EN_ATTENTE;

  @Column(length = 500)
  private String notes;

  @Column(length = 100)
  private String ward;

  @Column(length = 50)
  private String bedNumber;

  // ---- Saga step 2: bed reservation (PR #4b) ----
  @Column(name = "bed_reserved_at")
  private Instant bedReservedAt;

  // ---- Saga step 3: insurance / mutual (PR #5) ----
  @Column(length = 50)
  private String mutualNumber;

  @Column(length = 50)
  private String mutualCode;

  @Enumerated(EnumType.STRING)
  @Column(length = 30)
  private MutualStatus mutualStatus;

  @Column(unique = true, length = 100)
  private String idempotencyKey;

  @Column(name = "insurance_checked_at")
  private Instant insuranceCheckedAt;

  @Column(length = 500)
  private String insuranceMessage;

  @Column(name = "claim_number", length = 100)
  private String claimNumber;

  @Column(name = "closed_at")
  private Instant closedAt;

  @CreationTimestamp
  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(nullable = false)
  private Instant updatedAt;

  public Admission() {}

  public Admission(Patient patient, String ward, String notes) {
    this.patient = patient;
    this.ward = ward;
    this.notes = notes;
  }

  public UUID getId() {
    return id;
  }

  public void setId(UUID id) {
    this.id = id;
  }

  public Patient getPatient() {
    return patient;
  }

  public void setPatient(Patient patient) {
    this.patient = patient;
  }

  public AdmissionStatus getStatus() {
    return status;
  }

  public void setStatus(AdmissionStatus status) {
    this.status = status;
  }

  public String getNotes() {
    return notes;
  }

  public void setNotes(String notes) {
    this.notes = notes;
  }

  public String getWard() {
    return ward;
  }

  public void setWard(String ward) {
    this.ward = ward;
  }

  public String getBedNumber() {
    return bedNumber;
  }

  public void setBedNumber(String bedNumber) {
    this.bedNumber = bedNumber;
  }

  public Instant getBedReservedAt() {
    return bedReservedAt;
  }

  public void setBedReservedAt(Instant bedReservedAt) {
    this.bedReservedAt = bedReservedAt;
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

  public MutualStatus getMutualStatus() {
    return mutualStatus;
  }

  public void setMutualStatus(MutualStatus mutualStatus) {
    this.mutualStatus = mutualStatus;
  }

  public String getIdempotencyKey() {
    return idempotencyKey;
  }

  public void setIdempotencyKey(String idempotencyKey) {
    this.idempotencyKey = idempotencyKey;
  }

  public Instant getInsuranceCheckedAt() {
    return insuranceCheckedAt;
  }

  public void setInsuranceCheckedAt(Instant insuranceCheckedAt) {
    this.insuranceCheckedAt = insuranceCheckedAt;
  }

  public String getInsuranceMessage() {
    return insuranceMessage;
  }

  public void setInsuranceMessage(String insuranceMessage) {
    this.insuranceMessage = insuranceMessage;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }

  public String getClaimNumber() {
    return claimNumber;
  }

  public void setClaimNumber(String claimNumber) {
    this.claimNumber = claimNumber;
  }
  public Instant getClosedAt() {
    return closedAt;
  }

  public void setClosedAt(Instant closedAt) {
    this.closedAt = closedAt;
  }
}
