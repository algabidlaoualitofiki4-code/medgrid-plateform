package com.medgrid.telemetry.model.repository;

import com.medgrid.telemetry.model.VitalType;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument;
import java.time.Instant;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface VitalMeasurementRepository
    extends MongoRepository<VitalMeasurementDocument, String> {

  List<VitalMeasurementDocument> findByMetadataBedIdAndMeasuredAtBetweenOrderByMeasuredAtAsc(
      String bedId, Instant from, Instant to);

  List<VitalMeasurementDocument> findTopByMetadataBedIdAndMetadataVitalTypeOrderByMeasuredAtDesc(
      String bedId, VitalType type);
}
