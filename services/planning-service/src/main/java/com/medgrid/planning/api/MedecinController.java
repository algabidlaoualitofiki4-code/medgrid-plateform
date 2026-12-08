package com.medgrid.planning.api;

import com.medgrid.planning.service.MedecinService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class MedecinController {

    private final MedecinService service;

    public MedecinController(MedecinService service) {
        this.service = service;
    }

    @PostMapping("/medecins")
    public ResponseEntity<MedecinResponse> creer(@Valid @RequestBody MedecinRequest req) {
        var m = service.creer(req.nom(), req.prenom(), req.specialite());
        return ResponseEntity.status(HttpStatus.CREATED).body(MedecinResponse.from(m));
    }

    @GetMapping("/medecins")
    public PagedModel<MedecinResponse> lister(
            @RequestParam(required = false) String specialite,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return new PagedModel<>(service.lister(specialite, pageable).map(MedecinResponse::from));
    }

    @GetMapping("/medecins/{id}")
    public MedecinResponse consulter(@PathVariable UUID id) {
        return MedecinResponse.from(service.consulter(id));
    }

    @PutMapping("/medecins/{id}")
    public MedecinResponse modifier(@PathVariable UUID id, @Valid @RequestBody MedecinRequest req) {
        return MedecinResponse.from(service.modifier(id, req.nom(), req.prenom(), req.specialite()));
    }

    @DeleteMapping("/medecins/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactiver(@PathVariable UUID id) {
        service.desactiver(id);
    }

    @PostMapping("/medecins/{id}/creneaux")
    public ResponseEntity<CreneauResponse> ajouterCreneau(@PathVariable UUID id,
                                                          @Valid @RequestBody CreerCreneauRequest req) {
        var c = service.ajouterCreneau(id, req.debut(), req.fin());
        return ResponseEntity.status(HttpStatus.CREATED).body(CreneauResponse.from(c));
    }

    @DeleteMapping("/creneaux/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimerCreneau(@PathVariable UUID id) {
        service.supprimerCreneau(id);
    }
}