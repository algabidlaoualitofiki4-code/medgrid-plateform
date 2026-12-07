package com.medgrid.billing.controller;

import com.medgrid.billing.domain.InvoiceStatus;
import com.medgrid.billing.dto.FactureDtos.CreateRequest;
import com.medgrid.billing.dto.FactureDtos.FactureResponse;
import com.medgrid.billing.dto.FactureDtos.PagedResponse;
import com.medgrid.billing.dto.FactureDtos.PaymentRequest;
import com.medgrid.billing.dto.FactureDtos.Synthese;
import com.medgrid.billing.dto.FactureDtos.TariffResponse;
import com.medgrid.billing.service.InvoiceFinalizationService;
import com.medgrid.billing.service.InvoiceService;
import com.medgrid.billing.service.TariffService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/factures")
public class FactureController {

    private final InvoiceService service;
    private final TariffService tariffService;
    private final InvoiceFinalizationService finalization;

    public FactureController(
            InvoiceService service,
            TariffService tariffService,
            InvoiceFinalizationService finalization) {
        this.service = service;
        this.tariffService = tariffService;
        this.finalization = finalization;
    }

    @PostMapping
    public ResponseEntity<FactureResponse> create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateRequest request) {
        InvoiceService.CreateResult result = service.create(idempotencyKey, request);
        // 201 for a new invoice, 200 when the same Idempotency-Key is replayed
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(result.invoice());
    }

    @GetMapping
    public PagedResponse<FactureResponse> list(
            @RequestParam(value = "statut", required = false) InvoiceStatus statut,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return service.list(statut, pageable);
    }

    @GetMapping("/synthese")
    public Synthese synthese() {
        return service.synthese();
    }

    @GetMapping("/tarifs")
    public List<TariffResponse> tarifs() {
        return tariffService.list();
    }

    @GetMapping("/{id}")
    public FactureResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/{id}/emission")
    public FactureResponse issue(@PathVariable UUID id) {
        return service.issue(id);
    }

    /** Applies the mutuelle share (SOAP CloseClaim) and issues a draft invoice: "retry now". */
    @PostMapping("/{id}/regularisation")
    public FactureResponse regularise(@PathVariable UUID id) {
        finalization.finalizeInvoice(id);
        return service.get(id);
    }

    @PostMapping("/{id}/paiements")
    public FactureResponse pay(@PathVariable UUID id, @Valid @RequestBody PaymentRequest request) {
        return service.pay(id, request.montant());
    }

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        InvoiceService.PdfFile file = service.pdf(id);
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(file.content());
    }
}