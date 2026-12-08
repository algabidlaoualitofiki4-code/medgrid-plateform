package com.medgrid.alert.sse;

import com.medgrid.alert.api.AlerteDto;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class SseHub {
    private final Set<SseEmitter> emitters = new CopyOnWriteArraySet<>();

    public SseEmitter subscribe(List<AlerteDto> rattrapage) {
        SseEmitter e = new SseEmitter(0L);
        emitters.add(e);
        e.onCompletion(() -> emitters.remove(e));
        e.onTimeout(() -> emitters.remove(e));
        e.onError(x -> emitters.remove(e));
        synchronized (e) {
            try {
                e.send(SseEmitter.event().comment("connecte"));
                for (AlerteDto a : rattrapage) envoyer(e, a);
            } catch (Exception ex) { emitters.remove(e); }
        }
        return e;
    }

    public void diffuser(AlerteDto a) { emitters.forEach(e -> envoyer(e, a)); }

    private void envoyer(SseEmitter e, AlerteDto a) {
        synchronized (e) {
            try {
                e.send(SseEmitter.event().id(String.valueOf(a.id())).name("alerte").data(a, MediaType.APPLICATION_JSON));
            } catch (Exception ex) { emitters.remove(e); }
        }
    }

    @Scheduled(fixedRate = 15000)
    public void battement() {
        emitters.forEach(e -> {
            synchronized (e) {
                try { e.send(SseEmitter.event().comment("ping")); } catch (Exception ex) { emitters.remove(e); }
            }
        });
    }
}