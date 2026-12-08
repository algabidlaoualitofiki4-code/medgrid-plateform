package com.medgrid.simulator.view;

import com.medgrid.simulator.model.DeviceProfile;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;

public record BurstSimulationRequest(
    @Min(1) @Max(2_000) int count,
    @Size(max = 52) List<String> bedIds,
    @Size(max = 4) List<String> unitIds,
    DeviceProfile profile) {}
