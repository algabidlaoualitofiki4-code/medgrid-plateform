package com.medgrid.billing.service;

import com.medgrid.billing.client.InsuranceClient;
import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceStatus;
import com.medgrid.billing.exception.InsuranceRejectedException;
import com.medgrid.billing.exception.InsuranceUnavailableException;
import com.medgrid.billing.exception.InvoiceNotFoundException;
import com.medgrid.billing.repository.InvoiceRepository;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import java.math.BigDecimal;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceFinalizationService {

    public enum Outcome { ISSUED, REJECTED, PENDING, SKIPPED }

    private static final Logger log = LoggerFactory.getLogger(InvoiceFinalizationService.class);

    private final InvoiceRepository invoices;
    private final InsuranceClient insurance;
    private final InvoiceEventRecorder events;

    public InvoiceFinalizationService(
            InvoiceRepository invoices, InsuranceClient insurance, InvoiceEventRecorder events) {
        this.invoices = invoices;
        this.insurance = insurance;
        this.events = events;
    }

    /** Applies the mutuelle share and issues a draft invoice. Safe to call repeatedly. */
    @Transactional
    public Outcome finalizeInvoice(UUID id) {
        Invoice invoice = invoices.findById(id).orElseThrow(() -> new InvoiceNotFoundException(id));
        if (invoice.getStatus() != InvoiceStatus.BROUILLON) {
            return Outcome.SKIPPED;
        }

        String claim = invoice.getClaimNumber();
        if (claim == null || claim.isBlank()) { // no mutuelle: the patient pays everything
            invoice.applyInsurance(BigDecimal.ZERO);
            invoice.issue();
            events.invoiceIssued(invoice);
            return Outcome.ISSUED;
        }

        try {
            BigDecimal covered = closeOrRecover(claim, invoice.getTotalAmount());
            invoice.applyInsurance(covered);
            invoice.issue();
            events.invoiceIssued(invoice);
            return Outcome.ISSUED;
        } catch (InsuranceRejectedException e) {
            log.warn("Insurance rejected invoice {}: {}", invoice.getInvoiceNumber(), e.getMessage());
            invoice.reject();
            return Outcome.REJECTED;
        } catch (InsuranceUnavailableException | CallNotPermittedException e) {
            log.warn("Insurance unavailable, invoice {} stays in BROUILLON for retry", invoice.getInvoiceNumber());
            return Outcome.PENDING;
        }
    }

    private BigDecimal closeOrRecover(String claim, BigDecimal total) {
        try {
            return insurance.closeClaim(claim, total);
        } catch (InsuranceRejectedException e) {
            if ("CLAIM_ALREADY_CLOSED".equals(e.getCode())) {
                // a previous attempt succeeded but we lost the answer: read the amount back
                return insurance.reimbursedAmount(claim);
            }
            throw e;
        }
    }
}