package com.medgrid.alert.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "evenement_traite")
public class EvenementTraite {
    @Id private String eventId;
    private OffsetDateTime traiteAt = OffsetDateTime.now();
    protected EvenementTraite() { }
    public EvenementTraite(String eventId) { this.eventId = eventId; }
}