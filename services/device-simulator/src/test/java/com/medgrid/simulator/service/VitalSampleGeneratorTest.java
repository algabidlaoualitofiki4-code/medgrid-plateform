package com.medgrid.simulator.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.medgrid.simulator.model.DeviceCatalog;
import com.medgrid.simulator.model.DeviceProfile;
import com.medgrid.simulator.model.SimulatedDevice;
import com.medgrid.simulator.model.VitalType;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class VitalSampleGeneratorTest {

  @Test
  void generatesTimestampedSamplesForEveryVitalTypeAndProfile() {
    VitalSampleGenerator generator =
        new VitalSampleGenerator(
            Clock.fixed(Instant.parse("2026-12-08T00:00:00Z"), ZoneOffset.UTC));
    SimulatedDevice device =
        new SimulatedDevice(
            "SIM-USI-A-01", "USI-A-01", "USI-A", "SIM-PAT-001", DeviceProfile.NORMAL);

    Set<VitalType> generatedTypes =
        Arrays.stream(VitalType.values())
            .map(type -> generator.generate(device, type))
            .peek(
                sample -> {
                  assertEquals(device.getDeviceId(), sample.deviceId());
                  assertEquals(device.getBedId(), sample.bedId());
                  assertEquals(device.getPatientId(), sample.patientId());
                  assertNotNull(sample.measuredAt());
                  assertTrue(Double.isFinite(sample.value()));
                })
            .map(sample -> sample.type())
            .collect(Collectors.toSet());

    assertEquals(Set.of(VitalType.values()), generatedTypes);
    for (DeviceProfile profile : DeviceProfile.values()) {
      device.setProfile(profile);
      for (VitalType type : VitalType.values()) {
        var sample = generator.generate(device, type);
        assertEquals(type.unit(), sample.unit());
        assertTrue(sample.value() >= minimum(type));
        assertTrue(sample.value() <= maximum(type));
      }
    }
  }

  @Test
  void catalogueCoversAllRequestedUnitsAndAtLeastFiftyBeds() {
    DeviceCatalog catalog = new DeviceCatalog();

    assertEquals(52, catalog.all().size());
    assertEquals(
        Set.of("USI-A", "USI-B", "URG-1", "MED-1"),
        catalog.all().stream().map(SimulatedDevice::getUnitId).collect(Collectors.toSet()));
  }

  private double minimum(VitalType type) {
    return switch (type) {
      case HEART_RATE -> 35;
      case SPO2 -> 70;
      case BLOOD_PRESSURE_SYS -> 65;
      case BLOOD_PRESSURE_DIA -> 35;
      case TEMPERATURE -> 32;
    };
  }

  private double maximum(VitalType type) {
    return switch (type) {
      case HEART_RATE -> 220;
      case SPO2 -> 100;
      case BLOOD_PRESSURE_SYS -> 250;
      case BLOOD_PRESSURE_DIA -> 150;
      case TEMPERATURE -> 43;
    };
  }
}
