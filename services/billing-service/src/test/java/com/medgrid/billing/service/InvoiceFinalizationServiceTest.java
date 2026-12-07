package com.medgrid.billing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.medgrid.billing.client.InsuranceClient;
import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceLine;
import com.medgrid.billing.domain.InvoiceStatus;
import com.medgrid.billing.exception.InsuranceRejectedException;
import com.medgrid.billing.exception.InsuranceUnavailableException;
import com.medgrid.billing.repository.InvoiceRepository;
import com.medgrid.billing.service.InvoiceFinalizationService.Outcome;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InvoiceFinalizationServiceTest {

    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final InsuranceClient insurance = mock(InsuranceClient.class);
    private final InvoiceEventRecorder events = mock(InvoiceEventRecorder.class);
    private final InvoiceFinalizationService service =
            new InvoiceFinalizationService(invoices, insurance, events);
    private final UUID id = UUID.randomUUID();

    // total = 2 x 50.00 = 100.00
    private Invoice draft(String claimNumber) {
        Invoice invoice =
                new Invoice(
                        "FAC-1",
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        "TN-100001",
                        List.of(new InvoiceLine("CONS01", "Consultation", 2, new BigDecimal("50.00"))));
        invoice.setClaimNumber(claimNumber);
        when(invoices.findById(id)).thenReturn(Optional.of(invoice));
        return invoice;
    }

    @Test
    void withoutClaimThePatientPaysEverything() {
        Invoice invoice = draft(null);

        assertThat(service.finalizeInvoice(id)).isEqualTo(Outcome.ISSUED);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.EMISE);
        assertThat(invoice.getInsuranceShare()).isEqualByComparingTo("0.00");
        assertThat(invoice.getPatientShare()).isEqualByComparingTo("100.00");
    }

    @Test
    void appliesTheMutuelleShareAndIssues() {
        Invoice invoice = draft("CLM-1");
        when(insurance.closeClaim(eq("CLM-1"), any())).thenReturn(new BigDecimal("80.00"));

        assertThat(service.finalizeInvoice(id)).isEqualTo(Outcome.ISSUED);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.EMISE);
        assertThat(invoice.getInsuranceShare()).isEqualByComparingTo("80.00");
        assertThat(invoice.getPatientShare()).isEqualByComparingTo("20.00");
        verify(events).invoiceIssued(invoice);
    }

    @Test
    void staysDraftWhenInsuranceIsDown() {
        Invoice invoice = draft("CLM-1");
        when(insurance.closeClaim(eq("CLM-1"), any()))
                .thenThrow(new InsuranceUnavailableException("down", null));

        assertThat(service.finalizeInvoice(id)).isEqualTo(Outcome.PENDING);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.BROUILLON);
    }

    @Test
    void businessFaultRejectsTheInvoice() {
        Invoice invoice = draft("CLM-1");
        when(insurance.closeClaim(eq("CLM-1"), any()))
                .thenThrow(new InsuranceRejectedException("INVALID_CLAIM", "Unknown claim number"));

        assertThat(service.finalizeInvoice(id)).isEqualTo(Outcome.REJECTED);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.REJETEE);
        verify(events, never()).invoiceIssued(any());
    }

    @Test
    void recoversTheAmountWhenTheClaimWasAlreadyClosed() {
        Invoice invoice = draft("CLM-1");
        when(insurance.closeClaim(eq("CLM-1"), any()))
                .thenThrow(new InsuranceRejectedException("CLAIM_ALREADY_CLOSED", "Claim already closed"));
        when(insurance.reimbursedAmount("CLM-1")).thenReturn(new BigDecimal("80.00"));

        assertThat(service.finalizeInvoice(id)).isEqualTo(Outcome.ISSUED);
        assertThat(invoice.getInsuranceShare()).isEqualByComparingTo("80.00");
    }
}