package com.medgrid.telemetry.model.repository;

import com.medgrid.telemetry.model.BedStatus;
import com.medgrid.telemetry.model.document.BedDocument;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BedRepository extends MongoRepository<BedDocument, String> {

  List<BedDocument> findByUnitIdOrderByBedIdAsc(String unitId);

  List<BedDocument> findByUnitIdAndStatusOrderByBedIdAsc(String unitId, BedStatus status);

  long countByStatus(BedStatus status);

  long countByUnitIdAndStatus(String unitId, BedStatus status);
}
