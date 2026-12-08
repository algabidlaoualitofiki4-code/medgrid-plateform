package com.medgrid.telemetry.view.dto;

import com.medgrid.telemetry.model.BedStatus;
import java.util.Map;

public record BedSummaryResponse(
    String unitId, long total, long available, Map<BedStatus, Long> counts) {}
