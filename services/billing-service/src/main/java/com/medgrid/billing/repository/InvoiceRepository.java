package com.medgrid.billing.repository;

import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    Optional<Invoice> findByIdempotencyKey(String idempotencyKey);

    Optional<Invoice> findByAdmissionId(UUID admissionId);

    Page<Invoice> findByStatus(InvoiceStatus status, Pageable pageable);
}