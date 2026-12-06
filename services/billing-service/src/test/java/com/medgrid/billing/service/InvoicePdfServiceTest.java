package com.medgrid.billing.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceLine;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InvoicePdfServiceTest {

    @Test
    void rendersAValidPdf() {
        Invoice invoice =
                new Invoice(
                        "FAC-TEST",
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "TN-100001",
                        List.of(new InvoiceLine("CONS01", "Consultation", 2, new BigDecimal("50.00"))));
        invoice.applyInsurance(new BigDecimal("80.00"));
        invoice.issue();
        invoice.pay(new BigDecimal("5.00"));

        byte[] pdf = new InvoicePdfService().render(invoice);

        assertThat(pdf.length).isGreaterThan(500);
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }
}