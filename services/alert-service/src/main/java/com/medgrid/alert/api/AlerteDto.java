package com.medgrid.alert.api;

import com.medgrid.alert.domain.Alerte;
import java.time.Duration;
import java.time.OffsetDateTime;

public record AlerteDto(Long id, String bedId, String patientId, String type, double valeur, String regle,
                        String gravite, String statut, OffsetDateTime createdAt, OffsetDateTime acquitteeAt,
                        String acquitteePar, Long tempsReactionSecondes) {
    public static AlerteDto from(Alerte a) {
        Long reaction = a.getAcquitteeAt() == null ? null
                : Duration.between(a.getCreatedAt(), a.getAcquitteeAt()).toSeconds();
        return new AlerteDto(a.getId(), a.getBedId(), a.getPatientId(), a.getTypeMesure(), a.getValeur(),
                a.getRegle(), a.getGravite().name(), a.getStatut().name(), a.getCreatedAt(),
                a.getAcquitteeAt(), a.getAcquitteePar(), reaction);
    }
}