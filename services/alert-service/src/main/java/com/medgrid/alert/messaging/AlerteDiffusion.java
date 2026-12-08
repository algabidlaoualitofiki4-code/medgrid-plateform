package com.medgrid.alert.messaging;

import com.medgrid.alert.api.AlerteDto;
import com.medgrid.alert.sse.SseHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class AlerteDiffusion {
    private static final Logger log = LoggerFactory.getLogger(AlerteDiffusion.class);
    private final SseHub hub;
    private final RabbitTemplate rabbit;

    public AlerteDiffusion(SseHub hub, RabbitTemplate rabbit) { this.hub = hub; this.rabbit = rabbit; }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(AlerteDto a) {
        hub.diffuser(a);                                   // console : nouvelle alerte, acquittement ou résolution
        if (!"OUVERTE".equals(a.statut())) return;        // alerte.levee seulement pour une nouvelle alerte
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("alerteId", a.id());
            payload.put("gravite", a.gravite());
            payload.put("regle", a.regle());
            payload.put("patientId", a.patientId());
            payload.put("bedId", a.bedId());
            Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("eventId", UUID.randomUUID().toString());
            msg.put("eventType", "alerte.levee");
            msg.put("occurredAt", Instant.now().toString());
            msg.put("payload", payload);
            rabbit.convertAndSend(RabbitConfig.EXCHANGE, "alerte.levee", msg);
        } catch (Exception e) {
            log.warn("alerte.levee non publiée (bus indisponible) : alerte {}", a.id());
        }
    }
}