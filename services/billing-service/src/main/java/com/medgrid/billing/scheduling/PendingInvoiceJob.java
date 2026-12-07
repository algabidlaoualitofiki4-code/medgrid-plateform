package com.medgrid.billing.scheduling;

import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceStatus;
import com.medgrid.billing.repository.InvoiceRepository;
import com.medgrid.billing.service.InvoiceFinalizationService;
import org.quartz.JobExecutionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.quartz.QuartzJobBean;

/** Retries invoices created from events whose mutuelle step could not be completed yet. */
public class PendingInvoiceJob extends QuartzJobBean {

    private static final Logger log = LoggerFactory.getLogger(PendingInvoiceJob.class);

    @Autowired private InvoiceRepository invoices;
    @Autowired private InvoiceFinalizationService finalization;

    @Override
    protected void executeInternal(JobExecutionContext context) {
        var pending =
                invoices.findByStatusAndAutoFinalizeTrue(
                        InvoiceStatus.BROUILLON, PageRequest.of(0, 50, Sort.by("createdAt")));
        for (Invoice invoice : pending.getContent()) {
            try {
                finalization.finalizeInvoice(invoice.getId());
            } catch (RuntimeException e) {
                log.warn("Retry failed for invoice {}: {}", invoice.getInvoiceNumber(), e.toString());
            }
        }
    }
}