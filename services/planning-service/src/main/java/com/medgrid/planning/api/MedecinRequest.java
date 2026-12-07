package com.medgrid.planning.api;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record MedecinRequest(
        @NotBlank @Size(max = 100) String nom,
        @NotBlank @Size(max = 100) String prenom,
        @NotBlank @Size(max = 100) String specialite) { }