package com.medgrid.simulator.model;

public enum VitalType {
  HEART_RATE("bpm"),
  SPO2("%"),
  BLOOD_PRESSURE_SYS("mmHg"),
  BLOOD_PRESSURE_DIA("mmHg"),
  TEMPERATURE("°C");

  private final String unit;

  VitalType(String unit) {
    this.unit = unit;
  }

  public String unit() {
    return unit;
  }
}
