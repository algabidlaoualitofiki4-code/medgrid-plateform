package com.medgrid.simulator.view;

import com.medgrid.simulator.model.DeviceProfile;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;

public record StartSimulationRequest(
    @Size(max = 52) List<String> bedIds,
    @Size(max = 4) List<String> unitIds,
    DeviceProfile profile,
    @Min(1) Integer ratePerSecond,
    @Min(1) Integer durationSeconds) {}
