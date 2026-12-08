package com.medgrid.telemetry.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medgrid.telemetry.model.BedStatus;
import com.medgrid.telemetry.model.ClinicalSeverity;
import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.model.document.VitalMeasurementDocument;
import com.medgrid.telemetry.model.repository.BedRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.data.mongodb.core.CollectionOptions;
import org.springframework.data.mongodb.core.MongoOperations;

class TelemetryDataInitializerTest {

  @Test
  void createsTimeSeriesCollectionAndSeeds52BedsAcrossRequiredUnits() {
    MongoOperations mongoOperations = mock(MongoOperations.class);
    BedRepository bedRepository = mock(BedRepository.class);
    List<BedDocument> savedBeds = new ArrayList<>();

    when(mongoOperations.collectionExists("vital_measurements")).thenReturn(false);
    when(bedRepository.count()).thenReturn(0L);
    when(bedRepository.existsById(anyString())).thenReturn(false);
    when(bedRepository.save(any(BedDocument.class)))
        .thenAnswer(
            invocation -> {
              BedDocument bed = invocation.getArgument(0);
              savedBeds.add(bed);
              return bed;
            });

    new TelemetryDataInitializer(mongoOperations, bedRepository)
        .run(mock(ApplicationArguments.class));

    assertEquals(52, savedBeds.size());
    assertEquals(
        Set.of("USI-A", "USI-B", "URG-1", "MED-1"),
        savedBeds.stream().map(BedDocument::getUnitId).collect(Collectors.toSet()));
    assertEquals(52, savedBeds.stream().map(BedDocument::getBedId).distinct().count());
    assertEquals(
        Set.of(BedStatus.LIBRE, BedStatus.OCCUPE, BedStatus.NETTOYAGE, BedStatus.HORS_SERVICE),
        savedBeds.stream().map(BedDocument::getStatus).collect(Collectors.toSet()));
    assertEquals(
        Set.of(ClinicalSeverity.NORMAL, ClinicalSeverity.SURVEILLANCE, ClinicalSeverity.CRITIQUE),
        savedBeds.stream().map(BedDocument::getSeverity).collect(Collectors.toSet()));
    verify(mongoOperations)
        .createCollection(eq(VitalMeasurementDocument.class), any(CollectionOptions.class));
  }

  @Test
  void doesNotSeedWhenBedCatalogueAlreadyContainsDocuments() {
    MongoOperations mongoOperations = mock(MongoOperations.class);
    BedRepository bedRepository = mock(BedRepository.class);
    when(mongoOperations.collectionExists("vital_measurements")).thenReturn(true);
    when(bedRepository.count()).thenReturn(1L);

    new TelemetryDataInitializer(mongoOperations, bedRepository)
        .run(mock(ApplicationArguments.class));

    verify(bedRepository, org.mockito.Mockito.never()).save(any(BedDocument.class));
    verify(mongoOperations, org.mockito.Mockito.never())
        .createCollection(eq(VitalMeasurementDocument.class), any(CollectionOptions.class));
  }
}
