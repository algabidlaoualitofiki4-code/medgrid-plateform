package com.medgrid.planning.api;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
public record CreerRendezVousRequest(
        @NotNull UUID creneauId,
        @NotNull UUID patientId,
        @Size(max = 255) String motif) { }