package com.medgrid.planning.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "creneau")
public class Creneau {

    @Id
    private UUID id;

    @Column(name = "medecin_id", nullable = false)
    private UUID medecinId;

    @Column(nullable = false)
    private OffsetDateTime debut;

    @Column(nullable = false)
    private OffsetDateTime fin;

    @Version
    private Long version;

    protected Creneau() { }

    public Creneau(UUID medecinId, OffsetDateTime debut, OffsetDateTime fin) {
        if (!fin.isAfter(debut)) {
            throw new IllegalArgumentException("fin doit être après debut");
        }
        this.id = UUID.randomUUID();
        this.medecinId = medecinId;
        this.debut = debut;
        this.fin = fin;
    }

    public UUID getId() { return id; }
    public UUID getMedecinId() { return medecinId; }
    public OffsetDateTime getDebut() { return debut; }
    public OffsetDateTime getFin() { return fin; }
    public Long getVersion() { return version; }
}