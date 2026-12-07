package com.medgrid.billing.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class AdmissionClosedParserTest {

    private static final String JSON =
            """
            {"eventId":"11111111-1111-1111-1111-111111111111","eventType":"admission.cloturee",
             "admissionId":"22222222-2222-2222-2222-222222222222",
             "patientId":"33333333-3333-3333-3333-333333333333",
             "insuredNumber":"TN-100001","claimNumber":"CLM-1",
             "occurredAt":"2026-12-06T12:00:00Z","closedAt":"2026-12-06T12:00:00Z",
             "lines":[{"actCode":"SEJOUR","quantity":3},{"actCode":"LAB01","label":"x","quantity":1}],
             "somethingNew":"ignored"}
            """;

    @Test
    void parsesPlainJson() throws Exception {
        AdmissionClosedEvent e = AdmissionClosedParser.parse(JSON.getBytes(StandardCharsets.UTF_8));
        assertThat(e.insuredNumber()).isEqualTo("TN-100001");
        assertThat(e.claimNumber()).isEqualTo("CLM-1");
        assertThat(e.lines()).hasSize(2);
        assertThat(e.lines().get(0).quantity()).isEqualTo(3);
    }

    @Test
    void parsesDoubleEncodedJson() throws Exception {
        byte[] doubleEncoded = new ObjectMapper().writeValueAsBytes(JSON);
        AdmissionClosedEvent e = AdmissionClosedParser.parse(doubleEncoded);
        assertThat(e.admissionId().toString()).isEqualTo("22222222-2222-2222-2222-222222222222");
    }

    @Test
    void rejectsMessageWithoutLines() {
        String json =
                """
                {"eventId":"11111111-1111-1111-1111-111111111111",
                 "admissionId":"22222222-2222-2222-2222-222222222222",
                 "patientId":"33333333-3333-3333-3333-333333333333","lines":[]}
                """;
        assertThatThrownBy(() -> AdmissionClosedParser.parse(json.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidJson() {
        assertThatThrownBy(() -> AdmissionClosedParser.parse("not json".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(IOException.class);
    }
}