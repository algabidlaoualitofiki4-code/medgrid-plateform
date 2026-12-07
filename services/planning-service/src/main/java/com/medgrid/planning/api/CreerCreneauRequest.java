package com.medgrid.planning.api;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
public record CreerCreneauRequest(@NotNull OffsetDateTime debut, @NotNull OffsetDateTime fin) { }