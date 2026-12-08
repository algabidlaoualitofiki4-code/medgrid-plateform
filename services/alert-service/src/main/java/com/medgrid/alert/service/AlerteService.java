package com.medgrid.alert.service;

import com.medgrid.alert.api.AlerteDto;
import com.medgrid.alert.domain.*;
import com.medgrid.alert.domain.Alerte.Gravite;
import com.medgrid.alert.domain.Alerte.Statut;
import com.medgrid.alert.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class AlerteService {

    private static final Set<Statut> ACTIVES = EnumSet.of(Statut.OUVERTE, Statut.ACQUITTEE);

    private record Violation(String regle, Gravite gravite) { }
    // SpO2 < 90 : CRITIQUE vient du cahier des charges ; les autres seuils sont des valeurs courantes, modifiables ici
    private record Regle(String type, boolean inferieur, double seuil, Gravite g, String nom) {
        boolean viole(double v) { return inferieur ? v < seuil : v > seuil; }
    }
    private static final List<Regle> DEFAUTS = List.of(
            new Regle("SPO2", true, 90, Gravite.CRITIQUE, "SPO2_BASSE_CRITIQUE"),
            new Regle("FC", true, 40, Gravite.CRITIQUE, "FC_BASSE_CRITIQUE"),
            new Regle("FC", false, 130, Gravite.CRITIQUE, "FC_ELEVEE_CRITIQUE"),
            new Regle("TA_SYS", false, 180, Gravite.CRITIQUE, "TA_ELEVEE_CRITIQUE"),
            new Regle("TEMP", false, 39.5, Gravite.ALERTE, "TEMP_ELEVEE"));

    private final AlerteRepository alertes;
    private final SeuilPatientRepository seuils;
    private final EvenementTraiteRepository traites;
    private final ApplicationEventPublisher events;
    private final long silence;

    public AlerteService(AlerteRepository alertes, SeuilPatientRepository seuils, EvenementTraiteRepository traites,
                         ApplicationEventPublisher events, @Value("${alert.silence-seconds:60}") long silence) {
        this.alertes = alertes; this.seuils = seuils; this.traites = traites;
        this.events = events; this.silence = silence;
    }

    @Transactional
    public void traiter(String eventId, String bedId, String patientId, String type, double valeur) {
        if (traites.existsById(eventId)) return;                       // idempotence
        traites.save(new EvenementTraite(eventId));

        Optional<Violation> v = evaluer(patientId, type, valeur);
        if (v.isEmpty()) {                                             // retour à la normale
            for (Alerte a : alertes.findByBedIdAndTypeMesureAndStatutIn(bedId, type, ACTIVES)) {
                a.resoudre();
                events.publishEvent(AlerteDto.from(a));
            }
            return;
        }
        String regle = v.get().regle();
        if (alertes.existsByBedIdAndRegleAndStatutIn(bedId, regle, ACTIVES)) return;            // dédoublonnage
        if (alertes.existsByBedIdAndRegleAndCreatedAtAfter(bedId, regle,
                OffsetDateTime.now().minusSeconds(silence))) return;                            // silence
        Alerte a = alertes.save(new Alerte(bedId, patientId, type, valeur, regle, v.get().gravite()));
        events.publishEvent(AlerteDto.from(a));
    }

    private Optional<Violation> evaluer(String patientId, String type, double valeur) {
        if (patientId != null) {
            Optional<SeuilPatient> perso = seuils.findByPatientIdAndTypeMesure(patientId, type);
            if (perso.isPresent()) {                                   // le seuil du médecin remplace le défaut
                SeuilPatient s = perso.get();
                if (s.getMinValeur() != null && valeur < s.getMinValeur())
                    return Optional.of(new Violation("SEUIL_PATIENT_" + type + "_BAS", Gravite.ALERTE));
                if (s.getMaxValeur() != null && valeur > s.getMaxValeur())
                    return Optional.of(new Violation("SEUIL_PATIENT_" + type + "_HAUT", Gravite.ALERTE));
                return Optional.empty();
            }
        }
        return DEFAUTS.stream().filter(r -> r.type().equals(type) && r.viole(valeur)).findFirst()
                .map(r -> new Violation(r.nom(), r.g()));
    }

    @Transactional
    public AlerteDto acquitter(Long id, String par) {
        Alerte a = alertes.findById(id).orElseThrow(() -> new NoSuchElementException("Alerte introuvable : " + id));
        boolean deja = a.getStatut() == Statut.ACQUITTEE;
        a.acquitter(par);
        AlerteDto dto = AlerteDto.from(a);
        if (!deja) events.publishEvent(dto);
        return dto;
    }

    @Transactional(readOnly = true)
    public List<AlerteDto> lister(Statut statut) {
        return (statut == null ? alertes.findTop100ByOrderByIdDesc() : alertes.findTop100ByStatutOrderByIdDesc(statut))
                .stream().map(AlerteDto::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AlerteDto> apresId(long id) {
        return alertes.findByIdGreaterThanOrderByIdAsc(id).stream().map(AlerteDto::from).toList();
    }

    @Transactional
    public void definirSeuil(String patientId, String type, Double min, Double max) {
        if (min == null && max == null) throw new IllegalArgumentException("min ou max requis");
        if (min != null && max != null && min >= max) throw new IllegalArgumentException("min doit être < max");
        SeuilPatient s = seuils.findByPatientIdAndTypeMesure(patientId, type)
                .orElseGet(() -> new SeuilPatient(patientId, type));
        s.definir(min, max);
        seuils.save(s);
    }
}