package com.medgrid.telemetry.config;

import com.medgrid.telemetry.model.BedStatus;
import com.medgrid.telemetry.model.ClinicalSeverity;
import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument;
import com.medgrid.telemetry.model.repository.BedRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.CollectionOptions;
import org.springframework.data.mongodb.core.CollectionOptions.TimeSeriesOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.timeseries.Granularity;
import org.springframework.stereotype.Component;

@Component
public class TelemetryDataInitializer implements ApplicationRunner {

  private static final String[] UNIT_IDS = {"USI-A", "USI-B", "URG-1", "MED-1"};
  private static final int BEDS_PER_UNIT = 13;

  private final MongoOperations mongoOperations;
  private final BedRepository bedRepository;

  public TelemetryDataInitializer(MongoOperations mongoOperations, BedRepository bedRepository) {
    this.mongoOperations = mongoOperations;
    this.bedRepository = bedRepository;
  }

  @Override
  public void run(ApplicationArguments args) {
    createMeasurementsCollection();
    seedBeds();
  }

  private void createMeasurementsCollection() {
    if (!mongoOperations.collectionExists("vital_measurements")) {
      TimeSeriesOptions timeSeriesOptions =
          TimeSeriesOptions.timeSeries("measuredAt")
              .metaField("metadata")
              .granularity(Granularity.SECONDS);
      mongoOperations.createCollection(
          VitalMeasurementDocument.class, CollectionOptions.empty().timeSeries(timeSeriesOptions));
    }
  }

  private void seedBeds() {
    if (bedRepository.count() > 0) {
      return;
    }
    for (String unitId : UNIT_IDS) {
      for (int number = 1; number <= BEDS_PER_UNIT; number++) {
        String bedId = "%s-%02d".formatted(unitId, number);
        if (bedRepository.existsById(bedId)) {
          continue;
        }
        BedDocument bed =
            new BedDocument(bedId, unitId, initialStatus(number), initialSeverity(number));
        try {
          bedRepository.save(bed);
        } catch (DuplicateKeyException exception) {
          if (!bedRepository.existsById(bedId)) {
            throw exception;
          }
        }
      }
    }
  }

  private BedStatus initialStatus(int bedNumber) {
    return switch (bedNumber) {
      case 1, 2, 3, 4, 5, 6 -> BedStatus.LIBRE;
      case 7, 8, 9 -> BedStatus.OCCUPE;
      case 10 -> BedStatus.NETTOYAGE;
      case 11 -> BedStatus.HORS_SERVICE;
      default -> BedStatus.LIBRE;
    };
  }

  private ClinicalSeverity initialSeverity(int bedNumber) {
    return switch (bedNumber % 3) {
      case 0 -> ClinicalSeverity.CRITIQUE;
      case 1 -> ClinicalSeverity.NORMAL;
      default -> ClinicalSeverity.SURVEILLANCE;
    };
  }
}
