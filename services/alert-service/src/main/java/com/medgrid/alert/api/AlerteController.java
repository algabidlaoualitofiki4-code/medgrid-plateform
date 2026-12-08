package com.medgrid.alert.api;

import com.medgrid.alert.domain.Alerte;
import com.medgrid.alert.service.AlerteService;
import com.medgrid.alert.sse.SseHub;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/alertes")
public class AlerteController {

    private final AlerteService service;
    private final SseHub hub;

    public AlerteController(AlerteService service, SseHub hub) { this.service = service; this.hub = hub; }

    @GetMapping
    public List<AlerteDto> lister(@RequestParam(required = false) Alerte.Statut statut) {
        return service.lister(statut);
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestHeader(value = "Last-Event-ID", required = false) String lastEventId) {
        List<AlerteDto> rattrapage = List.of();
        if (lastEventId != null) {
            try { rattrapage = service.apresId(Long.parseLong(lastEventId.trim())); }
            catch (NumberFormatException ignore) { }
        }
        return hub.subscribe(rattrapage);
    }

    @PostMapping("/{id}/acquittement")
    public AlerteDto acquitter(@PathVariable Long id, Principal principal) {
        return service.acquitter(id, principal == null ? "dev" : principal.getName());
    }

    @PutMapping("/seuils/{patientId}/{type}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void seuil(@PathVariable String patientId, @PathVariable String type, @RequestBody SeuilRequest req) {
        service.definirSeuil(patientId, type.toUpperCase(), req.min(), req.max());
    }
}