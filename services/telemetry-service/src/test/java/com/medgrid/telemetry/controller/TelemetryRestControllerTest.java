package com.medgrid.telemetry.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.service.BedNotFoundException;
import com.medgrid.telemetry.service.BedService;
import com.medgrid.telemetry.service.InvalidBedTransitionException;
import com.medgrid.telemetry.view.TelemetryMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TelemetryRestControllerTest {

  @Test
  void missingBedReturnsRfc7807WithCorrelationTrace() throws Exception {
    BedService bedService =
        new BedService(null) {
          @Override
          public BedDocument getBed(String bedId) {
            throw new BedNotFoundException(bedId);
          }
        };
    MockMvc mockMvc = controller(bedService);

    mockMvc
        .perform(
            get("/api/v1/lits/UNKNOWN")
                .header(CorrelationIdFilter.CORRELATION_HEADER, "trace-bed-404"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value("Bed not found: UNKNOWN"))
        .andExpect(jsonPath("$.traceId").value("trace-bed-404"))
        .andExpect(header().string(CorrelationIdFilter.CORRELATION_HEADER, "trace-bed-404"));
  }

  @Test
  void invalidBedTransitionReturnsUnprocessableProblem() throws Exception {
    BedService bedService =
        new BedService(null) {
          @Override
          public BedDocument updateStatus(
              String bedId, com.medgrid.telemetry.view.dto.BedStatusUpdateRequest request) {
            throw new InvalidBedTransitionException("Transition is not permitted");
          }
        };
    MockMvc mockMvc = controller(bedService);

    mockMvc
        .perform(
            patch("/api/v1/lits/USI-A-01/statut")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"LIBRE\"}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value("Transition is not permitted"))
        .andExpect(jsonPath("$.traceId").isNotEmpty());
  }

  private MockMvc controller(BedService bedService) {
    return MockMvcBuilders.standaloneSetup(new BedController(bedService, new TelemetryMapper()))
        .setControllerAdvice(new TelemetryExceptionHandler())
        .addFilters(new CorrelationIdFilter())
        .build();
  }
}
