package com.medgrid.simulator.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class DeviceCatalog {

  private static final List<String> UNITS = List.of("USI-A", "USI-B", "URG-1", "MED-1");
  private final Map<String, SimulatedDevice> devices = new LinkedHashMap<>();

  public DeviceCatalog() {
    int patientNumber = 1;
    for (String unitId : UNITS) {
      for (int bedNumber = 1; bedNumber <= 13; bedNumber++) {
        String bedId = "%s-%02d".formatted(unitId, bedNumber);
        DeviceProfile profile =
            switch (bedNumber % 3) {
              case 0 -> DeviceProfile.CRITIQUE;
              case 1 -> DeviceProfile.NORMAL;
              default -> DeviceProfile.SURVEILLANCE;
            };
        devices.put(
            bedId,
            new SimulatedDevice(
                "SIM-%s".formatted(bedId),
                bedId,
                unitId,
                "SIM-PAT-%03d".formatted(patientNumber++),
                profile));
      }
    }
  }

  public synchronized List<SimulatedDevice> select(
      Collection<String> bedIds, Collection<String> unitIds) {
    Set<String> selectedUnits = Set.copyOf(unitIds);
    List<SimulatedDevice> selected = new ArrayList<>();
    for (SimulatedDevice device : devices.values()) {
      boolean matchesBed = bedIds.isEmpty() || bedIds.contains(device.getBedId());
      boolean matchesUnit = selectedUnits.isEmpty() || selectedUnits.contains(device.getUnitId());
      if (matchesBed && matchesUnit) {
        selected.add(device);
      }
    }
    if (selected.isEmpty()) {
      throw new IllegalArgumentException("The selected units or beds do not match any device");
    }
    if (bedIds.stream().anyMatch(bedId -> !devices.containsKey(bedId))) {
      throw new IllegalArgumentException("One or more requested bed IDs are unknown");
    }
    if (selectedUnits.stream().anyMatch(unitId -> !UNITS.contains(unitId))) {
      throw new IllegalArgumentException("One or more requested unit IDs are unknown");
    }
    return List.copyOf(selected);
  }

  public synchronized List<SimulatedDevice> all() {
    return List.copyOf(devices.values());
  }

  public synchronized SimulatedDevice getByDeviceId(String deviceId) {
    return devices.values().stream()
        .filter(device -> device.getDeviceId().equals(deviceId))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Unknown device: " + deviceId));
  }

  public synchronized void applyProfile(List<SimulatedDevice> selected, DeviceProfile profile) {
    selected.forEach(device -> device.setProfile(profile));
  }

  public List<String> unitIds() {
    return UNITS;
  }
}
