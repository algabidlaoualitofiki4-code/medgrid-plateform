package com.medgrid.planning.api;
import com.medgrid.planning.domain.Creneau;
import java.time.OffsetDateTime;
import java.util.UUID;
public record CreneauResponse(UUID id, UUID medecinId, OffsetDateTime debut, OffsetDateTime fin) {
    public static CreneauResponse from(Creneau c) {
        return new CreneauResponse(c.getId(), c.getMedecinId(), c.getDebut(), c.getFin());
    }
}