package com.medgrid.billing.dto;

import com.medgrid.billing.domain.Invoice;
import com.medgrid.billing.domain.InvoiceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class FactureDtos {

    private FactureDtos() {}

    public record LineRequest(
            @NotBlank String codeActe,
            @NotBlank String libelle,
            @Min(1) int quantite,
            @NotNull @DecimalMin("0.00") BigDecimal prixUnitaire) {}

    public record CreateRequest(
            @NotNull UUID admissionId,
            @NotNull UUID patientId,
            String numeroAssure,
            @NotEmpty @Valid List<LineRequest> lignes) {}

    public record PaymentRequest(@NotNull @DecimalMin("0.01") BigDecimal montant) {}

    public record LineResponse(
            String codeActe, String libelle, int quantite, BigDecimal prixUnitaire, BigDecimal total) {}

    public record FactureResponse(
            UUID id,
            String numero,
            UUID admissionId,
            UUID patientId,
            String numeroAssure,
            InvoiceStatus statut,
            List<LineResponse> lignes,
            BigDecimal total,
            BigDecimal partMutuelle,
            BigDecimal resteACharge,
            BigDecimal paye,
            BigDecimal soldeRestant,
            Instant creeLe,
            Instant emiseLe) {

        public static FactureResponse from(Invoice i) {
            return new FactureResponse(
                    i.getId(),
                    i.getInvoiceNumber(),
                    i.getAdmissionId(),
                    i.getPatientId(),
                    i.getInsuredNumber(),
                    i.getStatus(),
                    i.getLines().stream()
                            .map(
                                    l ->
                                            new LineResponse(
                                                    l.actCode(), l.label(), l.quantity(), l.unitPrice(), l.total()))
                            .toList(),
                    i.getTotalAmount(),
                    i.getInsuranceShare(),
                    i.getPatientShare(),
                    i.getPaidAmount(),
                    i.balanceDue(),
                    i.getCreatedAt(),
                    i.getIssuedAt());
        }
    }

    public record PagedResponse<T>(
            List<T> contenu, int page, int taille, long totalElements, int totalPages) {}
    public record StatusSummary(
            InvoiceStatus statut,
            long nombre,
            BigDecimal total,
            BigDecimal partMutuelle,
            BigDecimal resteACharge,
            BigDecimal paye) {}

    public record Synthese(
            List<StatusSummary> parStatut,
            BigDecimal totalFacture,
            BigDecimal totalMutuelle,
            BigDecimal totalPaye,
            BigDecimal totalEnAttente) {}
    public record TariffResponse(String codeActe, String libelle, BigDecimal prixUnitaire) {}
    public record CreateRequest(
            @NotNull UUID admissionId,
            @NotNull UUID patientId,
            String numeroAssure,
            String numeroDossier,
            @NotEmpty @Valid List<LineRequest> lignes) {}
}