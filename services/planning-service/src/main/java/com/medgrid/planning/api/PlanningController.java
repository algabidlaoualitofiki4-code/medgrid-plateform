package com.medgrid.planning.api;

import com.medgrid.planning.repository.CreneauRepository;
import com.medgrid.planning.service.RendezVousService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class PlanningController {

    private static final ZoneId ZONE = ZoneId.of("Africa/Tunis");

    private final CreneauRepository creneaux;
    private final RendezVousService service;

    public PlanningController(CreneauRepository creneaux, RendezVousService service) {
        this.creneaux = creneaux;
        this.service = service;
    }

    @GetMapping("/medecins/{id}/creneaux")
    public List<CreneauResponse> creneauxLibres(
            @PathVariable UUID id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        var from = date.atStartOfDay(ZONE).toOffsetDateTime();
        var to = date.plusDays(1).atStartOfDay(ZONE).toOffsetDateTime();
        return creneaux.findLibres(id, from, to).stream().map(CreneauResponse::from).toList();
    }

    @PostMapping("/rendez-vous")
    public ResponseEntity<RendezVousResponse> creer(@Valid @RequestBody CreerRendezVousRequest req) {
        var rdv = service.prendre(req.creneauId(), req.patientId(), req.motif());
        return ResponseEntity.status(HttpStatus.CREATED).body(RendezVousResponse.from(rdv));
    }

    @GetMapping("/rendez-vous/{id}")
    public RendezVousResponse consulter(@PathVariable UUID id) {
        return RendezVousResponse.from(service.consulter(id));
    }

    @PostMapping("/rendez-vous/{id}/annulation")
    public RendezVousResponse annuler(@PathVariable UUID id) {
        return RendezVousResponse.from(service.annuler(id));
    }

    @PutMapping("/rendez-vous/{id}/deplacement")
    public RendezVousResponse deplacer(@PathVariable UUID id,
                                       @Valid @RequestBody DeplacerRendezVousRequest req) {
        return RendezVousResponse.from(service.deplacer(id, req.nouveauCreneauId()));
    }
}