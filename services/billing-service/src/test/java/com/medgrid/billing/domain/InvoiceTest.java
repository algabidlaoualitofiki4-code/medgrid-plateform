package com.medgrid.billing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medgrid.billing.exception.InvalidInvoiceOperationException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InvoiceTest {

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    // 2 x 50.00 + 1 x 30.00 = 130.00
    private Invoice draft() {
        return new Invoice(
                "FAC-1",
                UUID.randomUUID(),
                UUID.randomUUID(),
                "TN-100001",
                List.of(
                        new InvoiceLine("CONS01", "Consultation", 2, d("50.00")),
                        new InvoiceLine("LAB01", "Blood test", 1, d("30.00"))));
    }

    @Test
    void totalIsSumOfLines() {
        Invoice i = draft();
        assertThat(i.getTotalAmount()).isEqualByComparingTo("130.00");
        assertThat(i.getPatientShare()).isEqualByComparingTo("130.00");
        assertThat(i.getStatus()).isEqualTo(InvoiceStatus.BROUILLON);
    }

    @Test
    void insuranceShareSplitsTotal() {
        Invoice i = draft();
        i.applyInsurance(d("104.00"));
        assertThat(i.getInsuranceShare()).isEqualByComparingTo("104.00");
        assertThat(i.getPatientShare()).isEqualByComparingTo("26.00");
    }

    @Test
    void insuranceShareIsCappedAtTotal() {
        Invoice i = draft();
        i.applyInsurance(d("500.00"));
        assertThat(i.getInsuranceShare()).isEqualByComparingTo("130.00");
        assertThat(i.getPatientShare()).isEqualByComparingTo("0.00");
    }

    @Test
    void fullyCoveredInvoiceIsPaidOnIssue() {
        Invoice i = draft();
        i.applyInsurance(d("130.00"));
        i.issue();
        assertThat(i.getStatus()).isEqualTo(InvoiceStatus.PAYEE);
    }

    @Test
    void partialThenFullPayment() {
        Invoice i = draft();
        i.applyInsurance(d("104.00"));
        i.issue();
        assertThat(i.getStatus()).isEqualTo(InvoiceStatus.EMISE);

        i.pay(d("10.00"));
        assertThat(i.getStatus()).isEqualTo(InvoiceStatus.PAYEE_PARTIELLEMENT);
        assertThat(i.balanceDue()).isEqualByComparingTo("16.00");

        i.pay(d("16.00"));
        assertThat(i.getStatus()).isEqualTo(InvoiceStatus.PAYEE);
        assertThat(i.balanceDue()).isEqualByComparingTo("0.00");
    }

    @Test
    void overpaymentIsRejected() {
        Invoice i = draft();
        i.applyInsurance(d("104.00"));
        i.issue();
        assertThatThrownBy(() -> i.pay(d("26.01")))
                .isInstanceOf(InvalidInvoiceOperationException.class);
    }

    @Test
    void paymentWithThreeDecimalsIsRejected() {
        Invoice i = draft();
        i.issue();
        assertThatThrownBy(() -> i.pay(d("1.005")))
                .isInstanceOf(InvalidInvoiceOperationException.class);
    }

    @Test
    void cannotPayDraftOrRejectedInvoice() {
        Invoice draft = draft();
        assertThatThrownBy(() -> draft.pay(d("1.00")))
                .isInstanceOf(InvalidInvoiceOperationException.class);

        Invoice rejected = draft();
        rejected.reject();
        assertThat(rejected.getStatus()).isEqualTo(InvoiceStatus.REJETEE);
        assertThatThrownBy(() -> rejected.pay(d("1.00")))
                .isInstanceOf(InvalidInvoiceOperationException.class);
    }

    @Test
    void cannotChangeInsuranceAfterIssue() {
        Invoice i = draft();
        i.issue();
        assertThatThrownBy(() -> i.applyInsurance(d("10.00")))
                .isInstanceOf(InvalidInvoiceOperationException.class);
    }

    @Test
    void invoiceNeedsLines() {
        assertThatThrownBy(
                () -> new Invoice("FAC-2", UUID.randomUUID(), UUID.randomUUID(), null, List.of()))
                .isInstanceOf(InvalidInvoiceOperationException.class);
    }
}