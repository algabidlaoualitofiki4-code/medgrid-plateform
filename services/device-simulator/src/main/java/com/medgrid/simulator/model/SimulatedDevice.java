package com.medgrid.simulator.model;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class SimulatedDevice {

  private final String deviceId;
  private final String bedId;
  private final String unitId;
  private final String patientId;
  private final AtomicBoolean connected = new AtomicBoolean(true);
  private final AtomicLong generatedCount = new AtomicLong();
  private final AtomicLong sentCount = new AtomicLong();
  private volatile DeviceProfile profile;
  private volatile Instant lastSeenAt;

  public SimulatedDevice(
      String deviceId, String bedId, String unitId, String patientId, DeviceProfile profile) {
    this.deviceId = deviceId;
    this.bedId = bedId;
    this.unitId = unitId;
    this.patientId = patientId;
    this.profile = profile;
  }

  public String getDeviceId() {
    return deviceId;
  }

  public String getBedId() {
    return bedId;
  }

  public String getUnitId() {
    return unitId;
  }

  public String getPatientId() {
    return patientId;
  }

  public DeviceProfile getProfile() {
    return profile;
  }

  public void setProfile(DeviceProfile profile) {
    this.profile = profile;
  }

  public boolean isConnected() {
    return connected.get();
  }

  public void setConnected(boolean connected) {
    this.connected.set(connected);
  }

  public long incrementGenerated() {
    return generatedCount.incrementAndGet();
  }

  public void addSent(long count) {
    sentCount.addAndGet(count);
  }

  public long getGeneratedCount() {
    return generatedCount.get();
  }

  public long getSentCount() {
    return sentCount.get();
  }

  public Instant getLastSeenAt() {
    return lastSeenAt;
  }

  public void markSeen(Instant at) {
    lastSeenAt = at;
  }
}
