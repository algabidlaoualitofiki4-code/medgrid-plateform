package com.medgrid.telemetry.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.medgrid.telemetry.model.document.VitalMeasurementDocument;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument.VitalMetadata;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.CollectionOptions;
import org.springframework.data.mongodb.core.CollectionOptions.TimeSeriesOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.timeseries.Granularity;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class VitalMeasurementTimeSeriesIntegrationTest {

  @Container private static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

  @Test
  void persistsMeasurementInMongoTimeSeriesCollectionWithRequiredMetadata() {
    try (MongoClient client = MongoClients.create(MONGO.getReplicaSetUrl())) {
      MongoOperations operations = new MongoTemplate(client, "telemetry_time_series_test");
      TimeSeriesOptions seriesOptions =
          TimeSeriesOptions.timeSeries("measuredAt")
              .metaField("metadata")
              .granularity(Granularity.SECONDS);
      operations.createCollection(
          VitalMeasurementDocument.class, CollectionOptions.empty().timeSeries(seriesOptions));

      Instant measuredAt = Instant.parse("2026-01-02T03:04:05Z");
      VitalMeasurementDocument measurement =
          new VitalMeasurementDocument(
              new VitalMetadata(
                  "USI-A-01", "PAT-TEST", VitalType.SPO2, "%", "SIM-USI-A-01"),
              98.0,
              measuredAt);
      operations.insert(measurement);

      assertTrue(operations.collectionExists("vital_measurements"));
      VitalMeasurementDocument stored = operations.findAll(VitalMeasurementDocument.class).get(0);
      assertEquals(measuredAt, stored.getMeasuredAt());
      assertEquals("USI-A-01", stored.getMetadata().bedId());
      assertEquals("PAT-TEST", stored.getMetadata().patientId());
      assertEquals(VitalType.SPO2, stored.getMetadata().vitalType());
      assertEquals("%", stored.getMetadata().unit());
      assertEquals("SIM-USI-A-01", stored.getMetadata().deviceId());
      assertEquals(98.0, stored.getValue());
    }
  }
}
