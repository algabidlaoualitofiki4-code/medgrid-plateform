package com.medgrid.telemetry.service;

import com.medgrid.telemetry.model.VitalType;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument.VitalMetadata;
import com.medgrid.telemetry.model.repository.VitalMeasurementRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

@Service
public class VitalTelemetryService {

  private static final int MAX_HISTORY_LIMIT = 2_000;

  private final VitalMeasurementRepository measurementRepository;
  private final MongoTemplate mongoTemplate;

  public VitalTelemetryService(
      VitalMeasurementRepository measurementRepository, MongoTemplate mongoTemplate) {
    this.measurementRepository = measurementRepository;
    this.mongoTemplate = mongoTemplate;
  }

  public VitalMeasurementDocument ingest(
      String bedId,
      String patientId,
      VitalType type,
      double value,
      String unit,
      Instant measuredAt) {
    return ingest(bedId, patientId, type, value, unit, measuredAt, null);
  }

  public VitalMeasurementDocument ingest(
      String bedId,
      String patientId,
      VitalType type,
      double value,
      String unit,
      Instant measuredAt,
      String deviceId) {
    if (bedId == null || bedId.isBlank()) {
      throw new IllegalArgumentException("bedId is required");
    }
    if (type == null) {
      throw new IllegalArgumentException("Vital type is required");
    }
    if (!Double.isFinite(value)) {
      throw new IllegalArgumentException("Vital value must be finite");
    }
    if (unit == null || unit.isBlank()) {
      throw new IllegalArgumentException("Vital unit is required");
    }
    if (measuredAt == null) {
      throw new IllegalArgumentException("Measurement timestamp is required");
    }
    String normalizedPatientId = patientId == null || patientId.isBlank() ? "" : patientId.trim();
    String normalizedDeviceId = deviceId == null || deviceId.isBlank() ? null : deviceId.trim();
    VitalMeasurementDocument measurement =
        new VitalMeasurementDocument(
            new VitalMetadata(bedId, normalizedPatientId, type, unit.trim(), normalizedDeviceId),
            value,
            measuredAt);
    return measurementRepository.save(measurement);
  }

  public List<VitalMeasurementDocument> latestForBed(String bedId) {
    List<VitalMeasurementDocument> latest = new ArrayList<>();
    for (VitalType type : VitalType.values()) {
      measurementRepository
          .findTopByMetadataBedIdAndMetadataVitalTypeOrderByMeasuredAtDesc(bedId, type)
          .stream()
          .findFirst()
          .ifPresent(latest::add);
    }
    latest.sort((left, right) -> left.getMeasuredAt().compareTo(right.getMeasuredAt()));
    return latest;
  }

  public List<VitalMeasurementDocument> history(
      String bedId, VitalType type, Instant from, Instant to, int requestedLimit) {
    if (bedId == null || bedId.isBlank()) {
      throw new IllegalArgumentException("bedId is required");
    }
    if (from != null && to != null && from.isAfter(to)) {
      throw new IllegalArgumentException("from must not be after to");
    }
    int limit = Math.max(1, Math.min(requestedLimit, MAX_HISTORY_LIMIT));
    Criteria criteria = Criteria.where("metadata.bedId").is(bedId);
    if (type != null) {
      criteria = criteria.and("metadata.vitalType").is(type);
    }
    if (from != null || to != null) {
      Criteria time = Criteria.where("measuredAt");
      if (from != null) {
        time.gte(from);
      }
      if (to != null) {
        time.lte(to);
      }
      criteria = new Criteria().andOperator(criteria, time);
    }
    Query query =
        Query.query(criteria).with(Sort.by(Sort.Direction.DESC, "measuredAt")).limit(limit);
    List<VitalMeasurementDocument> measurements =
        mongoTemplate.find(query, VitalMeasurementDocument.class);
    Collections.reverse(measurements);
    return measurements;
  }
}
