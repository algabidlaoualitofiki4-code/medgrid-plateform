package com.medgrid.insurance.controller;

import com.medgrid.insurance.service.CoverageService;
import com.medgrid.insurance.ws.VerifyCoverageResponse;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/mutuelle")
public class CoverageController {

    private final CoverageService coverageService;

    public CoverageController(CoverageService coverageService) {
        this.coverageService = coverageService;
    }

    @GetMapping("/couverture")
    public CoverageDto couverture(
            @RequestParam("numeroAssure") String numeroAssure,
            @RequestParam("acte") String acte,
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate careDate = date != null ? date : LocalDate.now();
        VerifyCoverageResponse r = coverageService.verify(numeroAssure, acte, careDate);
        return new CoverageDto(
                r.isEligible(), r.getMutuelleCode(), r.getCoverageRate(), r.getRemainingCeiling());
    }
}