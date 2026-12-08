package com.medgrid.telemetry.view.dto;

import java.time.Instant;
import java.util.List;

public record VitalSeriesResponse(
    String bedId, Instant from, Instant to, List<VitalSignResponse> measurements) {}
