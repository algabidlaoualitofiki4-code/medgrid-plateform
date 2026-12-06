package com.medgrid.insurance.service;

import com.medgrid.insurance.domain.Claim;
import com.medgrid.insurance.domain.InsurancePolicy;
import com.medgrid.insurance.exception.InsuranceFaultException;
import com.medgrid.insurance.repository.ClaimRepository;
import com.medgrid.insurance.repository.InsurancePolicyRepository;
import com.medgrid.insurance.ws.CloseClaimResponse;
import com.medgrid.insurance.ws.FaultCodeType;
import com.medgrid.insurance.ws.GetClaimStatusResponse;
import com.medgrid.insurance.ws.RequestPreApprovalResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.GregorianCalendar;
import java.util.UUID;
import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClaimService {

    private final InsurancePolicyRepository policies;
    private final ClaimRepository claims;

    public ClaimService(InsurancePolicyRepository policies, ClaimRepository claims) {
        this.policies = policies;
        this.claims = claims;
    }

    @Transactional
    public RequestPreApprovalResponse preApprove(
            String insuredNumber, String actCode, BigDecimal estimatedAmount) {
        if (estimatedAmount == null || estimatedAmount.signum() <= 0) {
            throw fault(FaultCodeType.INVALID_CLAIM, "Estimated amount must be positive");
        }
        InsurancePolicy policy = policies.findByInsuredNumber(insuredNumber)
                .orElseThrow(() -> fault(FaultCodeType.INVALID_POLICY, "Unknown insured number"));
        if (!policy.isValidOn(LocalDate.now())) {
            throw fault(FaultCodeType.INVALID_POLICY, "Policy not valid today");
        }
        if (actCode.toUpperCase().startsWith("COS")) {
            throw fault(FaultCodeType.COVERAGE_REFUSED, "Act not covered: " + actCode);
        }
        if (policy.remainingCeiling().signum() <= 0) {
            throw fault(FaultCodeType.CEILING_EXCEEDED, "Annual ceiling reached");
        }

        BigDecimal covered = covered(policy, estimatedAmount);
        Claim claim = claims.save(new Claim(
                "CLM-" + shortId(), "APR-" + shortId(), insuredNumber, actCode,
                estimatedAmount, covered));

        RequestPreApprovalResponse response = new RequestPreApprovalResponse();
        response.setApprovalNumber(claim.getApprovalNumber());
        response.setClaimNumber(claim.getClaimNumber());
        response.setCoveredAmount(covered);
        return response;
    }

    @Transactional(readOnly = true)
    public GetClaimStatusResponse status(String claimNumber) {
        Claim claim = find(claimNumber);
        GetClaimStatusResponse response = new GetClaimStatusResponse();
        response.setClaimNumber(claim.getClaimNumber());
        response.setStatus(claim.getStatus().name());
        response.setReimbursedAmount(claim.getReimbursedAmount());
        return response;
    }

    @Transactional
    public CloseClaimResponse close(String claimNumber, BigDecimal finalAmount) {
        Claim claim = find(claimNumber);
        if (claim.getStatus() == Claim.Status.CLOSED) {
            throw fault(FaultCodeType.CLAIM_ALREADY_CLOSED, "Claim already closed");
        }
        if (finalAmount == null || finalAmount.signum() <= 0) {
            throw fault(FaultCodeType.INVALID_CLAIM, "Final amount must be positive");
        }
        InsurancePolicy policy = policies.findForUpdate(claim.getInsuredNumber())
                .orElseThrow(() -> fault(FaultCodeType.INVALID_POLICY, "Policy not found"));

        BigDecimal finalCovered = covered(policy, finalAmount);
        policy.consume(finalCovered);
        Instant now = Instant.now();
        claim.close(finalCovered, now);

        CloseClaimResponse response = new CloseClaimResponse();
        response.setConfirmed(true);
        response.setClosedAt(toXml(now));
        response.setFinalCoveredAmount(finalCovered);
        return response;
    }

    private BigDecimal covered(InsurancePolicy policy, BigDecimal amount) {
        BigDecimal byRate =
                amount.multiply(policy.getCoverageRate()).setScale(2, RoundingMode.HALF_UP);
        return byRate.min(policy.remainingCeiling());
    }

    private Claim find(String claimNumber) {
        return claims.findByClaimNumber(claimNumber)
                .orElseThrow(() -> fault(FaultCodeType.INVALID_CLAIM, "Unknown claim number"));
    }

    private static InsuranceFaultException fault(FaultCodeType code, String message) {
        return new InsuranceFaultException(code, message);
    }

    private static String shortId() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private static XMLGregorianCalendar toXml(Instant instant) {
        try {
            GregorianCalendar cal = GregorianCalendar.from(instant.atZone(java.time.ZoneOffset.UTC));
            return DatatypeFactory.newInstance().newXMLGregorianCalendar(cal);
        } catch (DatatypeConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }
}