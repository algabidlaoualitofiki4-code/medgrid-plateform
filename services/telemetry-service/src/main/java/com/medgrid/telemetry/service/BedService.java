package com.medgrid.telemetry.service;

import com.medgrid.telemetry.model.BedStatus;
import com.medgrid.telemetry.model.document.BedDocument;
import com.medgrid.telemetry.model.repository.BedRepository;
import com.medgrid.telemetry.view.dto.BedStatusUpdateRequest;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class BedService {

  private final BedRepository bedRepository;

  public BedService(BedRepository bedRepository) {
    this.bedRepository = bedRepository;
  }

  public List<BedDocument> listBeds(String unitId, BedStatus status, String search) {
    List<BedDocument> beds =
        unitId == null || unitId.isBlank()
            ? bedRepository.findAll(Sort.by("unitId", "bedId"))
            : bedRepository.findByUnitIdOrderByBedIdAsc(unitId);
    return beds.stream()
        .filter(bed -> status == null || bed.getStatus() == status)
        .filter(
            bed ->
                search == null
                    || search.isBlank()
                    || bed.getBedId().toLowerCase().contains(search.trim().toLowerCase())
                    || (bed.getPatientId() != null
                        && bed.getPatientId().toLowerCase().contains(search.trim().toLowerCase())))
        .toList();
  }

  public BedDocument getBed(String bedId) {
    return bedRepository.findById(bedId).orElseThrow(() -> new BedNotFoundException(bedId));
  }

  public List<BedDocument> getAvailableBeds(String unitId) {
    if (unitId == null || unitId.isBlank()) {
      return bedRepository.findAll(Sort.by("unitId", "bedId")).stream()
          .filter(bed -> bed.getStatus() == BedStatus.LIBRE)
          .toList();
    }
    return bedRepository.findByUnitIdAndStatusOrderByBedIdAsc(unitId, BedStatus.LIBRE);
  }

  public Map<BedStatus, Long> countByStatus(String unitId) {
    EnumMap<BedStatus, Long> counts = new EnumMap<>(BedStatus.class);
    for (BedStatus status : BedStatus.values()) {
      counts.put(
          status,
          unitId == null || unitId.isBlank()
              ? bedRepository.countByStatus(status)
              : bedRepository.countByUnitIdAndStatus(unitId, status));
    }
    return counts;
  }

  public BedDocument reserveBed(
      String unitId, String admissionId, String patientId, String preferredBedId) {
    requireText(unitId, "unitId");
    requireText(admissionId, "admissionId");

    List<BedDocument> candidates;
    if (preferredBedId != null && !preferredBedId.isBlank()) {
      BedDocument preferred = getBed(preferredBedId);
      if (!preferred.getUnitId().equals(unitId)) {
        throw new BedConflictException("Preferred bed is not in the requested unit");
      }
      candidates = List.of(preferred);
    } else {
      candidates = bedRepository.findByUnitIdAndStatusOrderByBedIdAsc(unitId, BedStatus.LIBRE);
    }

    for (BedDocument candidate : candidates) {
      if (candidate.getStatus() != BedStatus.LIBRE) {
        continue;
      }
      candidate.setStatus(BedStatus.OCCUPE);
      candidate.setAdmissionId(admissionId);
      candidate.setPatientId(patientId);
      candidate.setUpdatedAt(Instant.now());
      try {
        return bedRepository.save(candidate);
      } catch (OptimisticLockingFailureException exception) {
        if (preferredBedId != null && !preferredBedId.isBlank()) {
          throw new BedConflictException("Bed was reserved by another request");
        }
      }
    }
    throw new BedConflictException("No available bed could be reserved");
  }

  public BedDocument releaseBed(String bedId, String admissionId) {
    requireText(admissionId, "admissionId");
    BedDocument current = getBed(bedId);
    if (current.getStatus() != BedStatus.OCCUPE || !admissionId.equals(current.getAdmissionId())) {
      throw new BedConflictException("Bed is not occupied by this admission");
    }
    current.setStatus(BedStatus.NETTOYAGE);
    current.setAdmissionId(null);
    current.setPatientId(null);
    current.setUpdatedAt(Instant.now());
    try {
      return bedRepository.save(current);
    } catch (OptimisticLockingFailureException exception) {
      throw new BedConflictException("Bed state changed before it could be released");
    }
  }

  public BedDocument updateStatus(String bedId, BedStatusUpdateRequest request) {
    BedDocument current = getBed(bedId);
    if (request.expectedVersion() != null
        && !request.expectedVersion().equals(current.getVersion())) {
      throw new BedConflictException("Bed was changed by another request");
    }
    if (request.status() == current.getStatus()) {
      return current;
    }
    if (request.status() == BedStatus.OCCUPE) {
      return reserveBed(current.getUnitId(), request.admissionId(), request.patientId(), bedId);
    }
    if (request.status() == BedStatus.NETTOYAGE) {
      return releaseBed(bedId, request.admissionId());
    }
    if (!isAllowedTransition(current.getStatus(), request.status())) {
      throw new InvalidBedTransitionException(
          "Transition not allowed: " + current.getStatus() + " -> " + request.status());
    }

    current.setStatus(request.status());
    current.setUpdatedAt(Instant.now());
    try {
      return bedRepository.save(current);
    } catch (OptimisticLockingFailureException exception) {
      throw new BedConflictException("Bed was changed by another request");
    }
  }

  private boolean isAllowedTransition(BedStatus from, BedStatus to) {
    return switch (from) {
      case LIBRE -> to == BedStatus.HORS_SERVICE;
      case NETTOYAGE -> to == BedStatus.LIBRE || to == BedStatus.HORS_SERVICE;
      case HORS_SERVICE -> to == BedStatus.LIBRE;
      case OCCUPE -> false;
    };
  }

  private void requireText(String value, String field) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(field + " is required");
    }
  }
}
