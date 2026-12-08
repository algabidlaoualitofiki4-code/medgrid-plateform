package com.medgrid.alert.messaging;

import com.medgrid.alert.service.AlerteService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import java.util.Map;

@Component
public class MesureListener {
    private final AlerteService service;
    public MesureListener(AlerteService service) { this.service = service; }

    @SuppressWarnings("unchecked")
    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void on(Map<String, Object> msg) {
        Map<String, Object> d = msg.get("payload") instanceof Map<?, ?> p ? (Map<String, Object>) p : msg;
        Object eventId = premier(msg, "eventId");
        Object bed = premier(d, "bedId", "litId");
        Object type = premier(d, "vitalType", "type", "typeMesure");
        Object val = premier(d, "value", "valeur");
        if (eventId == null || bed == null || type == null || !(val instanceof Number n)) {
            throw new AmqpRejectAndDontRequeueException("mesure.recue invalide");   // vers la DLQ
        }
        Object patient = premier(d, "patientId");
        service.traiter(eventId.toString(), bed.toString(), patient == null ? null : patient.toString(),
                normaliser(type.toString()), n.doubleValue());
    }

    private static Object premier(Map<String, Object> m, String... cles) {
        for (String c : cles) if (m.get(c) != null) return m.get(c);
        return null;
    }

    private static String normaliser(String t) {
        return switch (t.toUpperCase()) {
            case "HEART_RATE", "HEARTRATE", "FC" -> "FC";
            case "SPO2" -> "SPO2";
            case "SYSTOLIC_BP", "TA_SYS", "TA" -> "TA_SYS";
            case "TEMPERATURE", "TEMP" -> "TEMP";
            default -> t.toUpperCase();
        };
    }
}