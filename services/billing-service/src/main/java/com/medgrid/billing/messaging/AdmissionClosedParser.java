package com.medgrid.billing.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;

public final class AdmissionClosedParser {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new JavaTimeModule());

    private AdmissionClosedParser() {}

    public static AdmissionClosedEvent parse(byte[] body) throws IOException {
        JsonNode node = MAPPER.readTree(body);
        if (node.isTextual()) { // JSON encoded twice by the producer
            node = MAPPER.readTree(node.asText());
        }
        AdmissionClosedEvent event = MAPPER.treeToValue(node, AdmissionClosedEvent.class);
        validate(event);
        return event;
    }

    private static void validate(AdmissionClosedEvent e) {
        if (e == null || e.eventId() == null || e.admissionId() == null || e.patientId() == null) {
            throw new IllegalArgumentException("eventId, admissionId and patientId are required");
        }
        if (e.lines() == null || e.lines().isEmpty()) {
            throw new IllegalArgumentException("At least one line is required");
        }
        for (AdmissionClosedEvent.Line line : e.lines()) {
            if (line.actCode() == null || line.actCode().isBlank() || line.quantity() < 1) {
                throw new IllegalArgumentException("Invalid line: " + line);
            }
        }
    }
}