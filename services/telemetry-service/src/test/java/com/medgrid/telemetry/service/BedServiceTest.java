package com.medgrid.telemetry.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medgrid.telemetry.model.BedStatus;
import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.model.repository.BedRepository;
import com.medgrid.telemetry.view.dto.BedStatusUpdateRequest;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;

class BedServiceTest {

  @Test
  void onlyOneConcurrentReservationCanWinForTheSameBed() throws Exception {
    BedRepository repository = mock(BedRepository.class);
    CountDownLatch bothReads = new CountDownLatch(2);
    AtomicLong persistedVersion = new AtomicLong(0);
    when(repository.findById("USI-A-01"))
        .thenAnswer(
            invocation -> {
              BedDocument snapshot = bed("USI-A-01", "USI-A", BedStatus.LIBRE);
              snapshot.setVersion(0L);
              bothReads.countDown();
              assertTrue(bothReads.await(5, TimeUnit.SECONDS));
              return Optional.of(snapshot);
            });
    when(repository.save(any(BedDocument.class)))
        .thenAnswer(
            invocation -> {
              BedDocument candidate = invocation.getArgument(0);
              synchronized (persistedVersion) {
                if (candidate.getVersion() != persistedVersion.get()) {
                  throw new OptimisticLockingFailureException("stale bed version");
                }
                candidate.setVersion(persistedVersion.incrementAndGet());
                return candidate;
              }
            });

    BedService service = new BedService(repository);
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      Future<Boolean> first = executor.submit(() -> tryReserve(service, "ADM-1"));
      Future<Boolean> second = executor.submit(() -> tryReserve(service, "ADM-2"));

      assertTrue(first.get(5, TimeUnit.SECONDS) ^ second.get(5, TimeUnit.SECONDS));
      assertEquals(1L, persistedVersion.get());
    } finally {
      executor.shutdownNow();
    }
  }

  @Test
  void permitsCleaningBedToBecomeAvailable() {
    BedRepository repository = mock(BedRepository.class);
    BedDocument cleaning = bed("MED-1-01", "MED-1", BedStatus.NETTOYAGE);
    cleaning.setVersion(2L);
    when(repository.findById("MED-1-01")).thenReturn(Optional.of(cleaning));
    when(repository.save(cleaning))
        .thenAnswer(
            invocation -> {
              BedDocument saved = invocation.getArgument(0);
              saved.setVersion(3L);
              return saved;
            });

    BedDocument updated =
        new BedService(repository)
            .updateStatus("MED-1-01", new BedStatusUpdateRequest(BedStatus.LIBRE, 2L, null, null));

    assertEquals(BedStatus.LIBRE, updated.getStatus());
    verify(repository).save(cleaning);
  }

  @Test
  void rejectsInvalidOccupiedToAvailableTransition() {
    BedRepository repository = mock(BedRepository.class);
    when(repository.findById("URG-1-01"))
        .thenReturn(Optional.of(bed("URG-1-01", "URG-1", BedStatus.OCCUPE)));

    assertThrows(
        InvalidBedTransitionException.class,
        () ->
            new BedService(repository)
                .updateStatus(
                    "URG-1-01", new BedStatusUpdateRequest(BedStatus.LIBRE, null, null, null)));

    verify(repository, never()).save(any(BedDocument.class));
  }

  private boolean tryReserve(BedService service, String admissionId) {
    try {
      service.reserveBed("USI-A", admissionId, null, "USI-A-01");
      return true;
    } catch (BedConflictException exception) {
      return false;
    }
  }

  private BedDocument bed(String bedId, String unitId, BedStatus status) {
    return new BedDocument(bedId, unitId, status);
  }
}
