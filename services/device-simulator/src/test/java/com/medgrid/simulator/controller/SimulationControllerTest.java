package com.medgrid.simulator.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medgrid.simulator.config.SimulatorProperties;
import com.medgrid.simulator.model.DeviceCatalog;
import com.medgrid.simulator.service.DeviceSimulationEngine;
import com.medgrid.simulator.service.VitalSampleGenerator;
import com.medgrid.simulator.service.VitalStreamer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SimulationControllerTest {

  private DeviceSimulationEngine engine;

  @AfterEach
  void closeEngine() {
    if (engine != null) {
      engine.close();
    }
  }

  @Test
  void invalidRateReturnsProblemDetailsAndPreservesCorrelationId() throws Exception {
    MockMvc mockMvc = controller();

    mockMvc
        .perform(
            put("/api/v1/simulateur/debit")
                .header(CorrelationIdFilter.HEADER_NAME, "sim-trace-400")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ratePerSecond\":2500,\"durationSeconds\":10}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value("ratePerSecond must be between 1 and 2000"))
        .andExpect(jsonPath("$.traceId").value("sim-trace-400"))
        .andExpect(header().string(CorrelationIdFilter.HEADER_NAME, "sim-trace-400"));
  }

  @Test
  void reportsCatalogueAndRejectsStartingTwice() throws Exception {
    MockMvc mockMvc = controller();

    mockMvc
        .perform(get("/api/v1/simulateur/appareils"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(52));
    mockMvc
        .perform(
            post("/api/v1/simulateur/demarrer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"bedIds\":[\"USI-A-01\"],\"profile\":\"NORMAL\","
                        + "\"ratePerSecond\":10,\"durationSeconds\":30}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.state").value("RUNNING"))
        .andExpect(jsonPath("$.selectedDeviceCount").value(1));
    mockMvc
        .perform(post("/api/v1/simulateur/demarrer"))
        .andExpect(status().isConflict())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.detail").value("A simulation is already running"))
        .andExpect(jsonPath("$.traceId").isNotEmpty());
  }

  private MockMvc controller() {
    SimulatorProperties properties = new SimulatorProperties();
    DeviceCatalog catalog = new DeviceCatalog();
    VitalStreamer streamer =
        samples ->
            new com.medgrid.simulator.model.IngestResult(
                samples.size(), samples.size(), samples.size(), 0, "");
    engine = new DeviceSimulationEngine(catalog, new VitalSampleGenerator(), streamer, properties);
    SimulationController controller = new SimulationController(engine, properties);
    return MockMvcBuilders.standaloneSetup(controller)
        .setControllerAdvice(new SimulationExceptionHandler())
        .addFilters(new CorrelationIdFilter())
        .build();
  }
}
