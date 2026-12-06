package com.medgrid.insurance.controller;

import java.math.BigDecimal;

public record CoverageDto(
        boolean eligible,
        String mutuelleCode,
        BigDecimal coverageRate,
        BigDecimal remainingCeiling) {}