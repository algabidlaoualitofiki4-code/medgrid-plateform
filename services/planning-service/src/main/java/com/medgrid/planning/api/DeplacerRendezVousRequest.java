package com.medgrid.planning.api;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
public record DeplacerRendezVousRequest(@NotNull UUID nouveauCreneauId) { }