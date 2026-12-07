package com.medgrid.planning.api;
import com.medgrid.planning.domain.RendezVous;
import java.time.OffsetDateTime;
import java.util.UUID;
public record RendezVousResponse(UUID id, UUID creneauId, UUID medecinId, UUID patientId,
                                 String statut, String motif, OffsetDateTime createdAt) {
    public static RendezVousResponse from(RendezVous r) {
        return new RendezVousResponse(r.getId(), r.getCreneauId(), r.getMedecinId(),
                r.getPatientId(), r.getStatut().name(), r.getMotif(), r.getCreatedAt());
    }
}