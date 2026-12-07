package com.medgrid.billing.service;

import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceLine;
import com.medgrid.billing.domain.ProcessedEvent;
import com.medgrid.billing.messaging.AdmissionClosedEvent;
import com.medgrid.billing.repository.InvoiceRepository;
import com.medgrid.billing.repository.ProcessedEventRepository;
import com.medgrid.billing.service.TariffService.ActLine;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdmissionClosedHandler {

    private static final Logger log = LoggerFactory.getLogger(AdmissionClosedHandler.class);
    private static final String EVENT_TYPE = "admission.cloturee";

    private final ProcessedEventRepository processed;
    private final InvoiceRepository invoices;
    private final TariffService tariffs;

    public AdmissionClosedHandler(
            ProcessedEventRepository processed, InvoiceRepository invoices, TariffService tariffs) {
        this.processed = processed;
        this.invoices = invoices;
        this.tariffs = tariffs;
    }

    /** Returns true if a new invoice was created, false if the event was a duplicate. */
    @Transactional
    public boolean handle(AdmissionClosedEvent event) {
        if (processed.existsById(event.eventId())) {
            log.info("Duplicate event {} ignored", event.eventId());
            return false;
        }
        if (invoices.findByAdmissionId(event.admissionId()).isPresent()) {
            log.info("Admission {} already invoiced, event {} ignored", event.admissionId(), event.eventId());
            processed.saveAndFlush(new ProcessedEvent(event.eventId(), EVENT_TYPE));
            return false;
        }

        List<InvoiceLine> lines =
                tariffs.price(
                        event.lines().stream().map(l -> new ActLine(l.actCode(), l.quantity())).toList());
        Invoice invoice =
                new Invoice(
                        InvoiceService.newNumber(),
                        event.admissionId(),
                        event.patientId(),
                        event.insuredNumber(),
                        lines);
        invoice.setClaimNumber(event.claimNumber());
        invoice.setAutoFinalize(true);
        invoices.save(invoice);
        // same transaction: a failure rolls back both, a duplicate hits the primary key
        processed.saveAndFlush(new ProcessedEvent(event.eventId(), EVENT_TYPE));
        log.info("Invoice {} created for admission {}", invoice.getInvoiceNumber(), event.admissionId());
        return true;
    }
}