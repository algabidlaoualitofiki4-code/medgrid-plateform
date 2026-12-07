package com.medgrid.billing.domain;

import jakarta.persistence.Version;
import com.medgrid.billing.exception.InvalidInvoiceOperationException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "invoices")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Version
    private Long version;

    @Column(unique = true, length = 80)
    private String idempotencyKey;

    @Column(length = 40)
    private String claimNumber;

    @Column(nullable = false, columnDefinition = "boolean not null default false")
    private boolean autoFinalize;

    @Column(nullable = false, unique = true, length = 40)
    private String invoiceNumber;

    // unique: one invoice per admission, so a duplicated event can never bill twice
    @Column(nullable = false, unique = true)
    private UUID admissionId;

    @Column(nullable = false)
    private UUID patientId;

    @Column(length = 40)
    private String insuredNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private InvoiceStatus status = InvoiceStatus.BROUILLON;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "invoice_lines", joinColumns = @JoinColumn(name = "invoice_id"))
    private List<InvoiceLine> lines = new ArrayList<>();

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    // part mutuelle
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal insuranceShare = BigDecimal.ZERO.setScale(2);

    // reste à charge
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal patientShare;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO.setScale(2);

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant issuedAt;

    protected Invoice() {}

    public Invoice(
            String invoiceNumber,
            UUID admissionId,
            UUID patientId,
            String insuredNumber,
            List<InvoiceLine> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new InvalidInvoiceOperationException("An invoice needs at least one line");
        }
        for (InvoiceLine line : lines) {
            if (line.quantity() <= 0 || line.unitPrice().signum() < 0) {
                throw new InvalidInvoiceOperationException("Invalid line: " + line.actCode());
            }
        }
        this.invoiceNumber = invoiceNumber;
        this.admissionId = admissionId;
        this.patientId = patientId;
        this.insuredNumber = insuredNumber;
        this.lines = new ArrayList<>(lines);
        this.totalAmount =
                lines.stream().map(InvoiceLine::total).reduce(BigDecimal.ZERO, BigDecimal::add)
                        .setScale(2, RoundingMode.HALF_UP);
        this.patientShare = this.totalAmount;
    }

    /** Sets the mutuelle share (capped at the total); the rest is the patient's share. */
    public void applyInsurance(BigDecimal coveredByInsurance) {
        requireStatus(InvoiceStatus.BROUILLON);
        if (coveredByInsurance == null || coveredByInsurance.signum() < 0) {
            throw new InvalidInvoiceOperationException("Insurance share must be zero or positive");
        }
        this.insuranceShare = coveredByInsurance.min(totalAmount).setScale(2, RoundingMode.HALF_UP);
        this.patientShare = totalAmount.subtract(insuranceShare);
    }

    public void issue() {
        requireStatus(InvoiceStatus.BROUILLON);
        this.issuedAt = Instant.now();
        this.status = patientShare.signum() == 0 ? InvoiceStatus.PAYEE : InvoiceStatus.EMISE;
    }

    public void pay(BigDecimal amount) {
        if (status != InvoiceStatus.EMISE && status != InvoiceStatus.PAYEE_PARTIELLEMENT) {
            throw new InvalidInvoiceOperationException("Cannot pay an invoice in status " + status);
        }
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidInvoiceOperationException("Payment must be positive");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new InvalidInvoiceOperationException("Payment has more than 2 decimals");
        }
        BigDecimal payment = amount.setScale(2, RoundingMode.UNNECESSARY);
        if (payment.compareTo(balanceDue()) > 0) {
            throw new InvalidInvoiceOperationException("Payment exceeds the balance due");
        }
        this.paidAmount = paidAmount.add(payment);
        this.status =
                balanceDue().signum() == 0 ? InvoiceStatus.PAYEE : InvoiceStatus.PAYEE_PARTIELLEMENT;
    }

    public void reject() {
        if (status != InvoiceStatus.BROUILLON && status != InvoiceStatus.EMISE) {
            throw new InvalidInvoiceOperationException("Cannot reject an invoice in status " + status);
        }
        this.status = InvoiceStatus.REJETEE;
    }

    public BigDecimal balanceDue() {
        return patientShare.subtract(paidAmount);
    }

    private void requireStatus(InvoiceStatus expected) {
        if (status != expected) {
            throw new InvalidInvoiceOperationException(
                    "Expected status " + expected + " but was " + status);
        }
    }

    public UUID getId() { return id; }
    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }
    public String getInvoiceNumber() { return invoiceNumber; }
    public UUID getAdmissionId() { return admissionId; }
    public UUID getPatientId() { return patientId; }
    public String getInsuredNumber() { return insuredNumber; }
    public InvoiceStatus getStatus() { return status; }
    public List<InvoiceLine> getLines() { return List.copyOf(lines); }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getInsuranceShare() { return insuranceShare; }
    public BigDecimal getPatientShare() { return patientShare; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getIssuedAt() { return issuedAt; }
    public String getClaimNumber() { return claimNumber; }
    public void setClaimNumber(String claimNumber) { this.claimNumber = claimNumber; }
    public boolean isAutoFinalize() { return autoFinalize; }
    public void setAutoFinalize(boolean autoFinalize) { this.autoFinalize = autoFinalize; }
}