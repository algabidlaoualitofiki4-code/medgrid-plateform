package com.medgrid.insurance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "claims")
public class Claim {

    public enum Status { PRE_APPROVED, CLOSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String claimNumber;

    @Column(nullable = false, length = 40)
    private String approvalNumber;

    @Column(nullable = false, length = 40)
    private String insuredNumber;

    @Column(nullable = false, length = 40)
    private String actCode;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal estimatedAmount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal coveredAmount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal reimbursedAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PRE_APPROVED;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    private Instant closedAt;

    protected Claim() {}

    public Claim(String claimNumber, String approvalNumber, String insuredNumber,
                 String actCode, BigDecimal estimatedAmount, BigDecimal coveredAmount) {
        this.claimNumber = claimNumber;
        this.approvalNumber = approvalNumber;
        this.insuredNumber = insuredNumber;
        this.actCode = actCode;
        this.estimatedAmount = estimatedAmount;
        this.coveredAmount = coveredAmount;
    }

    public void close(BigDecimal finalCovered, Instant at) {
        this.reimbursedAmount = finalCovered;
        this.status = Status.CLOSED;
        this.closedAt = at;
    }

    public String getClaimNumber() { return claimNumber; }
    public String getApprovalNumber() { return approvalNumber; }
    public String getInsuredNumber() { return insuredNumber; }
    public BigDecimal getCoveredAmount() { return coveredAmount; }
    public BigDecimal getReimbursedAmount() { return reimbursedAmount; }
    public Status getStatus() { return status; }
    public Instant getClosedAt() { return closedAt; }
}