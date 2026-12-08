package com.medgrid.billing.service;

import com.medgrid.billing.dto.FactureDtos.StatusSummary;
import com.medgrid.billing.dto.FactureDtos.Synthese;
import java.util.Comparator;
import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceLine;
import com.medgrid.billing.domain.InvoiceStatus;
import com.medgrid.billing.dto.FactureDtos.CreateRequest;
import com.medgrid.billing.dto.FactureDtos.FactureResponse;
import com.medgrid.billing.dto.FactureDtos.PagedResponse;
import com.medgrid.billing.exception.InvoiceAlreadyExistsException;
import com.medgrid.billing.exception.InvoiceNotFoundException;
import com.medgrid.billing.repository.InvoiceRepository;
import java.math.BigDecimal;
import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceService {

    public record CreateResult(FactureResponse invoice, boolean created) {}
    public record PdfFile(String filename, byte[] content) {}

    private final InvoiceRepository invoices;
    private final InvoicePdfService pdfService;
    private final InvoiceEventRecorder events;

    public InvoiceService(
            InvoiceRepository invoices, InvoicePdfService pdfService, InvoiceEventRecorder events) {
        this.invoices = invoices;
        this.pdfService = pdfService;
        this.events = events;
    }

    @Transactional
    public CreateResult create(String idempotencyKey, CreateRequest request) {
        Optional<Invoice> replay = invoices.findByIdempotencyKey(idempotencyKey);
        if (replay.isPresent()) {
            return new CreateResult(FactureResponse.from(replay.get()), false);
        }
        if (invoices.findByAdmissionId(request.admissionId()).isPresent()) {
            throw new InvoiceAlreadyExistsException(request.admissionId());
        }
        List<InvoiceLine> lines =
                request.lignes().stream()
                        .map(l -> new InvoiceLine(l.codeActe(), l.libelle(), l.quantite(), l.prixUnitaire()))
                        .toList();
        Invoice invoice =
                new Invoice(
                        newNumber(), request.admissionId(), request.patientId(), request.numeroAssure(), lines);
        invoice.setIdempotencyKey(idempotencyKey);
        invoice.setClaimNumber(request.numeroDossier());
        return new CreateResult(FactureResponse.from(invoices.save(invoice)), true);
    }

    @Transactional(readOnly = true)
    public FactureResponse get(UUID id) {
        return FactureResponse.from(find(id));
    }


    @Transactional(readOnly = true)
    public PagedResponse<FactureResponse> list(InvoiceStatus status, Pageable pageable) {
        Page<Invoice> page =
                status == null ? invoices.findAll(pageable) : invoices.findByStatus(status, pageable);
        return new PagedResponse<>(
                page.getContent().stream().map(FactureResponse::from).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }

    @Transactional
    public FactureResponse issue(UUID id) {
        Invoice invoice = find(id);
        invoice.issue();
        events.invoiceIssued(invoice);
        return FactureResponse.from(invoice);
    }

    @Transactional
    public FactureResponse pay(UUID id, BigDecimal amount) {
        Invoice invoice = find(id);
        invoice.pay(amount);
        return FactureResponse.from(invoice);
    }
    @Transactional(readOnly = true)
    public PdfFile pdf(UUID id) {
        Invoice invoice = find(id);
        return new PdfFile(invoice.getInvoiceNumber() + ".pdf", pdfService.render(invoice));
    }
    @Transactional(readOnly = true)
    public Synthese synthese() {
        List<StatusSummary> rows =
                invoices.summarizeByStatus().stream()
                        .map(
                                r ->
                                        new StatusSummary(
                                                (InvoiceStatus) r[0],
                                                (Long) r[1],
                                                (BigDecimal) r[2],
                                                (BigDecimal) r[3],
                                                (BigDecimal) r[4],
                                                (BigDecimal) r[5]))
                        .sorted(Comparator.comparing(StatusSummary::statut))
                        .toList();

        BigDecimal total = BigDecimal.ZERO.setScale(2);
        BigDecimal mutuelle = total;
        BigDecimal paye = total;
        BigDecimal enAttente = total;
        for (StatusSummary s : rows) {
            boolean open =
                    s.statut() == InvoiceStatus.EMISE || s.statut() == InvoiceStatus.PAYEE_PARTIELLEMENT;
            if (open || s.statut() == InvoiceStatus.PAYEE) {
                total = total.add(s.total());
                mutuelle = mutuelle.add(s.partMutuelle());
                paye = paye.add(s.paye());
            }
            if (open) {
                enAttente = enAttente.add(s.resteACharge().subtract(s.paye()));
            }
        }
        return new Synthese(rows, total, mutuelle, paye, enAttente);
    }

    private Invoice find(UUID id) {
        return invoices.findById(id).orElseThrow(() -> new InvoiceNotFoundException(id));
    }

    public static String newNumber() {
        return "FAC-"
                + Year.now().getValue()
                + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}