package com.medgrid.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "tariffs")
public class Tariff {

    @Id
    @Column(length = 40)
    private String actCode;

    @Column(nullable = false, length = 120)
    private String label;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private boolean active = true;

    protected Tariff() {}

    public Tariff(String actCode, String label, BigDecimal unitPrice) {
        this.actCode = actCode;
        this.label = label;
        this.unitPrice = unitPrice;
    }

    public String getActCode() { return actCode; }
    public String getLabel() { return label; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public boolean isActive() { return active; }
}