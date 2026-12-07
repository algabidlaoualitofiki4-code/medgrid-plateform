package com.medgrid.audit.repository;

import com.medgrid.audit.domain.AuditEntry;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AuditEntryRepository extends MongoRepository<AuditEntry, String> { }