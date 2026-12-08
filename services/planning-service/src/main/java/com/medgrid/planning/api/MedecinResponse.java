package com.medgrid.planning.api;
import com.medgrid.planning.domain.Medecin;
import java.util.UUID;
public record MedecinResponse(UUID id, String nom, String prenom, String specialite, boolean actif) {
    public static MedecinResponse from(Medecin m) {
        return new MedecinResponse(m.getId(), m.getNom(), m.getPrenom(), m.getSpecialite(), m.isActif());
    }
}