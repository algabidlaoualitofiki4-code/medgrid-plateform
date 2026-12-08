package com.medgrid.telemetry.view;

import com.google.protobuf.Timestamp;
import com.medgrid.telemetry.model.ClinicalSeverity;
import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument.VitalMetadata;
import com.medgrid.telemetry.v1.BedReservation;
import com.medgrid.telemetry.v1.BedStatus;
import com.medgrid.telemetry.v1.VitalSign;
import com.medgrid.telemetry.view.dto.BedResponse;
import com.medgrid.telemetry.view.dto.VitalSignResponse;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class TelemetryMapper {

  public BedResponse toResponse(BedDocument bed) {
    return new BedResponse(
        bed.getBedId(),
        bed.getUnitId(),
        bed.getStatus(),
        bed.getAdmissionId(),
        bed.getPatientId(),
        bed.getUpdatedAt(),
        bed.getVersion(),
        bed.getSeverity());
  }

  public VitalSignResponse toResponse(VitalMeasurementDocument measurement) {
    VitalMetadata metadata = measurement.getMetadata();
    return new VitalSignResponse(
        metadata.bedId(),
        metadata.patientId(),
        metadata.unitId(),
        measurement.getType(),
        measurement.getValue(),
        measurement.getUnit(),
        measurement.getMeasuredAt(),
        ClinicalSeverity.INDETERMINE);
  }

  public BedStatus toProto(BedDocument bed) {
    return switch (bed.getStatus()) {
      case LIBRE -> BedStatus.LIBRE;
      case OCCUPE -> BedStatus.OCCUPE;
      case NETTOYAGE -> BedStatus.NETTOYAGE;
      case HORS_SERVICE -> BedStatus.HORS_SERVICE;
    };
  }

  public BedReservation toProtoReservation(String reservationId, BedDocument bed) {
    return BedReservation.newBuilder()
        .setReservationId(reservationId)
        .setBedId(bed.getBedId())
        .setUnitId(bed.getUnitId())
        .setStatus(toProto(bed))
        .setReservedAt(toProtoTimestamp(bed.getUpdatedAt()))
        .build();
  }

  public VitalSign toProto(VitalMeasurementDocument measurement) {
    VitalMetadata metadata = measurement.getMetadata();
    return VitalSign.newBuilder()
        .setBedId(metadata.bedId())
        .setPatientId(metadata.patientId() == null ? "" : metadata.patientId())
        .setType(toProto(measurement.getType()))
        .setValue(measurement.getValue())
        .setUnit(measurement.getUnit())
        .setMeasuredAt(toProtoTimestamp(measurement.getMeasuredAt()))
        .setDeviceId(metadata.deviceId() == null ? "" : metadata.deviceId())
        .build();
  }

  public VitalMeasurementDocument fromProto(VitalSign vitalSign) {
    Instant measuredAt =
        Instant.ofEpochSecond(
            vitalSign.getMeasuredAt().getSeconds(), vitalSign.getMeasuredAt().getNanos());
    return new VitalMeasurementDocument(
        new VitalMetadata(
            vitalSign.getBedId(),
            vitalSign.getPatientId().isBlank() ? null : vitalSign.getPatientId(),
            null,
            vitalSign.getUnit(),
            vitalSign.getDeviceId().isBlank() ? null : vitalSign.getDeviceId()),
        fromProto(vitalSign.getType()),
        vitalSign.getValue(),
        vitalSign.getUnit(),
        measuredAt);
  }

  public com.medgrid.telemetry.model.BedStatus fromProto(BedStatus status) {
    return switch (status) {
      case LIBRE -> com.medgrid.telemetry.model.BedStatus.LIBRE;
      case OCCUPE -> com.medgrid.telemetry.model.BedStatus.OCCUPE;
      case NETTOYAGE -> com.medgrid.telemetry.model.BedStatus.NETTOYAGE;
      case HORS_SERVICE -> com.medgrid.telemetry.model.BedStatus.HORS_SERVICE;
      case BED_STATUS_UNSPECIFIED, UNRECOGNIZED ->
          throw new IllegalArgumentException("Unspecified bed status");
    };
  }

  public com.medgrid.telemetry.model.VitalType fromProto(com.medgrid.telemetry.v1.VitalType type) {
    return switch (type) {
      case HEART_RATE -> com.medgrid.telemetry.model.VitalType.HEART_RATE;
      case SPO2 -> com.medgrid.telemetry.model.VitalType.SPO2;
      case BLOOD_PRESSURE_SYS -> com.medgrid.telemetry.model.VitalType.BLOOD_PRESSURE_SYS;
      case BLOOD_PRESSURE_DIA -> com.medgrid.telemetry.model.VitalType.BLOOD_PRESSURE_DIA;
      case TEMPERATURE -> com.medgrid.telemetry.model.VitalType.TEMPERATURE;
      case VITAL_TYPE_UNSPECIFIED, UNRECOGNIZED ->
          throw new IllegalArgumentException("Unspecified vital type");
    };
  }

  public com.medgrid.telemetry.v1.VitalType toProto(com.medgrid.telemetry.model.VitalType type) {
    return switch (type) {
      case HEART_RATE -> com.medgrid.telemetry.v1.VitalType.HEART_RATE;
      case SPO2 -> com.medgrid.telemetry.v1.VitalType.SPO2;
      case BLOOD_PRESSURE_SYS -> com.medgrid.telemetry.v1.VitalType.BLOOD_PRESSURE_SYS;
      case BLOOD_PRESSURE_DIA -> com.medgrid.telemetry.v1.VitalType.BLOOD_PRESSURE_DIA;
      case TEMPERATURE -> com.medgrid.telemetry.v1.VitalType.TEMPERATURE;
    };
  }

  private Timestamp toProtoTimestamp(Instant instant) {
    return Timestamp.newBuilder()
        .setSeconds(instant.getEpochSecond())
        .setNanos(instant.getNano())
        .build();
  }
}
