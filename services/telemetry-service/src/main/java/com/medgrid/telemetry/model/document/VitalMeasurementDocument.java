package com.medgrid.telemetry.model.document;

import com.medgrid.telemetry.model.VitalType;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.TimeSeries;
import org.springframework.data.mongodb.core.timeseries.Granularity;

@Document("vital_measurements")
@TimeSeries(timeField = "measuredAt", metaField = "metadata", granularity = Granularity.SECONDS)
public class VitalMeasurementDocument {

  @Id private String id;

  private VitalMetadata metadata;
  private double value;
  private Instant measuredAt;

  public VitalMeasurementDocument() {}

  public VitalMeasurementDocument(
      VitalMetadata metadata, VitalType type, double value, String unit, Instant measuredAt) {
    this(
        new VitalMetadata(metadata.bedId(), metadata.patientId(), type, unit, metadata.deviceId()),
        value,
        measuredAt);
  }

  public VitalMeasurementDocument(VitalMetadata metadata, double value, Instant measuredAt) {
    this.metadata = metadata;
    this.value = value;
    this.measuredAt = measuredAt;
  }

  public String getId() {
    return id;
  }

  public VitalMetadata getMetadata() {
    return metadata;
  }

  public VitalType getType() {
    return metadata == null ? null : metadata.vitalType();
  }

  public double getValue() {
    return value;
  }

  public String getUnit() {
    return metadata == null ? null : metadata.unit();
  }

  public Instant getMeasuredAt() {
    return measuredAt;
  }

  public record VitalMetadata(
      String bedId, String patientId, VitalType vitalType, String unit, String deviceId) {

    public VitalMetadata(String bedId, String patientId, VitalType vitalType, String unit) {
      this(bedId, patientId, vitalType, unit, null);
    }

    public VitalMetadata(String bedId, String patientId, String legacyUnitId) {
      this(bedId, patientId, null, legacyUnitId, null);
    }

    public String unitId() {
      return null;
    }
  }
}
