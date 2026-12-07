package com.medgrid.audit.api;

import com.medgrid.audit.domain.AuditEntry;
import com.medgrid.audit.service.AuditSearchService;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    private final AuditSearchService service;

    public AuditController(AuditSearchService service) { this.service = service; }

    @GetMapping
    public PagedModel<AuditEntry> rechercher(
            @RequestParam(required = false) String patient,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(service.rechercher(patient, from, to, page, size));
    }
}