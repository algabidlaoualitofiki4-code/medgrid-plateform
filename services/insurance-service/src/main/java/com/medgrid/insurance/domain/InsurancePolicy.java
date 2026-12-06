package com.medgrid.insurance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "policies")
public class InsurancePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String insuredNumber;

    @Column(nullable = false, length = 20)
    private String mutuelleCode;

    @Column(nullable = false, precision = 5, scale = 4)
    private BigDecimal coverageRate;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal annualCeiling;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal consumedAmount = BigDecimal.ZERO;

    @Column(nullable = false)
    private LocalDate validFrom;

    @Column(nullable = false)
    private LocalDate validTo;

    @Column(nullable = false)
    private boolean active = true;

    protected InsurancePolicy() {}

    public InsurancePolicy(
            String insuredNumber,
            String mutuelleCode,
            BigDecimal coverageRate,
            BigDecimal annualCeiling,
            BigDecimal consumedAmount,
            LocalDate validFrom,
            LocalDate validTo,
            boolean active) {
        this.insuredNumber = insuredNumber;
        this.mutuelleCode = mutuelleCode;
        this.coverageRate = coverageRate;
        this.annualCeiling = annualCeiling;
        this.consumedAmount = consumedAmount;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.active = active;
    }

    public BigDecimal remainingCeiling() {
        return annualCeiling.subtract(consumedAmount);
    }

    public void consume(BigDecimal amount) {
        this.consumedAmount = this.consumedAmount.add(amount);
    }

    public boolean isValidOn(LocalDate date) {
        return active && !date.isBefore(validFrom) && !date.isAfter(validTo);
    }

    public Long getId() { return id; }
    public String getInsuredNumber() { return insuredNumber; }
    public String getMutuelleCode() { return mutuelleCode; }
    public BigDecimal getCoverageRate() { return coverageRate; }
    public BigDecimal getAnnualCeiling() { return annualCeiling; }
    public BigDecimal getConsumedAmount() { return consumedAmount; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidTo() { return validTo; }
    public boolean isActive() { return active; }
}