package com.medgrid.billing.repository;

import java.util.List;
import org.springframework.data.jpa.repository.Query;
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

    @Query(
            """
            select i.status, count(i), sum(i.totalAmount), sum(i.insuranceShare),
                   sum(i.patientShare), sum(i.paidAmount)
            from Invoice i
            group by i.status
            """)
    List<Object[]> summarizeByStatus();
    Page<Invoice> findByStatusAndAutoFinalizeTrue(InvoiceStatus status, Pageable pageable);
}