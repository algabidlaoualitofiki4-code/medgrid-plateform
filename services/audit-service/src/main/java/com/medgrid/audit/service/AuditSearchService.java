package com.medgrid.audit.service;

import com.medgrid.audit.domain.AuditEntry;
import org.springframework.data.domain.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.List;

@Service
public class AuditSearchService {

    private final MongoTemplate mongo;

    public AuditSearchService(MongoTemplate mongo) { this.mongo = mongo; }

    public Page<AuditEntry> rechercher(String patient, Instant from, Instant to, int page, int size) {
        Query q = new Query();
        if (patient != null && !patient.isBlank()) q.addCriteria(Criteria.where("patientId").is(patient));
        if (from != null || to != null) {
            Criteria c = Criteria.where("horodatage");
            if (from != null) c = c.gte(from);
            if (to != null) c = c.lt(to);
            q.addCriteria(c);
        }
        long total = mongo.count(q, AuditEntry.class);
        Pageable p = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "horodatage"));
        List<AuditEntry> items = mongo.find(q.with(p), AuditEntry.class);
        return new PageImpl<>(items, p, total);
    }
}