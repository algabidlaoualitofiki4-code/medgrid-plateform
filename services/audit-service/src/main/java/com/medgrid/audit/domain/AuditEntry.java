package com.medgrid.audit.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

@Document("audit_entries")
public class AuditEntry {
    @Id private String id;
    @Indexed(unique = true) private String eventId;   // idempotence
    @Indexed private String patientId;                // pseudonyme, jamais de nom
    @Indexed private Instant horodatage;
    private String evenement;     // routing key : audit.acces, admission.creee...
    private String utilisateur;
    private String ressource;
    private String action;

    public AuditEntry() { }

    public AuditEntry(String eventId, String patientId, Instant horodatage, String evenement,
                      String utilisateur, String ressource, String action) {
        this.eventId = eventId; this.patientId = patientId; this.horodatage = horodatage;
        this.evenement = evenement; this.utilisateur = utilisateur;
        this.ressource = ressource; this.action = action;
    }

    public String getId() { return id; }
    public String getEventId() { return eventId; }
    public String getPatientId() { return patientId; }
    public Instant getHorodatage() { return horodatage; }
    public String getEvenement() { return evenement; }
    public String getUtilisateur() { return utilisateur; }
    public String getRessource() { return ressource; }
    public String getAction() { return action; }
}