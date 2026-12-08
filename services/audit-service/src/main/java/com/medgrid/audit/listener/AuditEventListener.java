package com.medgrid.audit.listener;

import com.medgrid.audit.config.RabbitConfig;
import com.medgrid.audit.domain.AuditEntry;
import com.medgrid.audit.repository.AuditEntryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.Map;

@Component
public class AuditEventListener {

    private static final Logger log = LoggerFactory.getLogger(AuditEventListener.class);
    private final AuditEntryRepository repo;

    public AuditEventListener(AuditEntryRepository repo) { this.repo = repo; }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void on(Map<String, Object> payload,
                   @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey) {
        String eventId = str(payload.get("eventId"));
        if (eventId == null) {
            // message invalide : va dans la file dead-letter, pas de boucle infinie
            throw new AmqpRejectAndDontRequeueException("eventId manquant");
        }
        String patientId = str(payload.get("patientId"));
        String ressource = str(payload.get("ressource"));
        if (ressource == null) ressource = routingKey;

        AuditEntry e = new AuditEntry(eventId, patientId, instant(payload.get("horodatage")),
                routingKey, str(payload.get("utilisateur")), ressource, str(payload.get("action")));
        try {
            repo.save(e);
        } catch (DuplicateKeyException dup) {
            log.debug("Evenement deja traite : {}", eventId); // livraison en double : idempotent
        }
        // ENF-03/04 : on ne journalise jamais le contenu du message
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }

    private static Instant instant(Object o) {
        try { return o == null ? Instant.now() : Instant.parse(o.toString()); }
        catch (Exception ex) { return Instant.now(); }
    }
}