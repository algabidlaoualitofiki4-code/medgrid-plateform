package com.medgrid.simulator.view;

import jakarta.validation.constraints.Min;

public record RateConfigRequest(@Min(1) int ratePerSecond, @Min(1) Integer durationSeconds) {}
