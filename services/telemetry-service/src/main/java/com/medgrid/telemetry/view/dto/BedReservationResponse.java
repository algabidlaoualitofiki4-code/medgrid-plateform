package com.medgrid.telemetry.view.dto;

import java.time.Instant;

public record BedReservationResponse(String reservationId, BedResponse bed, Instant reservedAt) {}
