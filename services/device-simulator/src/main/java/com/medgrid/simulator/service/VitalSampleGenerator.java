package com.medgrid.simulator.service;

import com.medgrid.simulator.model.DeviceProfile;
import com.medgrid.simulator.model.SimulatedDevice;
import com.medgrid.simulator.model.VitalSample;
import com.medgrid.simulator.model.VitalType;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class VitalSampleGenerator {

  private final Clock clock;

  public VitalSampleGenerator() {
    this(Clock.systemUTC());
  }

  VitalSampleGenerator(Clock clock) {
    this.clock = clock;
  }

  public VitalSample generate(SimulatedDevice device, VitalType type) {
    double value = generateValue(device.getProfile(), type);
    return new VitalSample(
        device.getDeviceId(),
        device.getBedId(),
        device.getPatientId(),
        type,
        value,
        type.unit(),
        Instant.now(clock));
  }

  private double generateValue(DeviceProfile profile, VitalType type) {
    double base =
        switch (profile) {
          case NORMAL ->
              switch (type) {
                case HEART_RATE -> 76;
                case SPO2 -> 98;
                case BLOOD_PRESSURE_SYS -> 118;
                case BLOOD_PRESSURE_DIA -> 76;
                case TEMPERATURE -> 36.8;
              };
          case SURVEILLANCE ->
              switch (type) {
                case HEART_RATE -> 102;
                case SPO2 -> 94;
                case BLOOD_PRESSURE_SYS -> 142;
                case BLOOD_PRESSURE_DIA -> 91;
                case TEMPERATURE -> 37.7;
              };
          case CRITIQUE ->
              switch (type) {
                case HEART_RATE -> 132;
                case SPO2 -> 88;
                case BLOOD_PRESSURE_SYS -> 174;
                case BLOOD_PRESSURE_DIA -> 108;
                case TEMPERATURE -> 39.1;
              };
        };
    double deviation = type == VitalType.TEMPERATURE ? 0.18 : 4.0;
    if (type == VitalType.SPO2) {
      deviation = 1.0;
    }
    double value = base + ThreadLocalRandom.current().nextGaussian() * deviation;
    value =
        switch (type) {
          case HEART_RATE -> clamp(value, 35, 220);
          case SPO2 -> clamp(value, 70, 100);
          case BLOOD_PRESSURE_SYS -> clamp(value, 65, 250);
          case BLOOD_PRESSURE_DIA -> clamp(value, 35, 150);
          case TEMPERATURE -> clamp(value, 32, 43);
        };
    return Math.round(value * 10.0) / 10.0;
  }

  private double clamp(double value, double minimum, double maximum) {
    return Math.max(minimum, Math.min(maximum, value));
  }
}
