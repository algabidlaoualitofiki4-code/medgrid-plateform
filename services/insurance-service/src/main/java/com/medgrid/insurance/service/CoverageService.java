package com.medgrid.insurance.service;

import com.medgrid.insurance.domain.InsurancePolicy;
import com.medgrid.insurance.exception.InsuranceFaultException;
import com.medgrid.insurance.repository.InsurancePolicyRepository;
import com.medgrid.insurance.ws.FaultCodeType;
import com.medgrid.insurance.ws.VerifyCoverageResponse;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CoverageService {

    private final InsurancePolicyRepository policies;

    public CoverageService(InsurancePolicyRepository policies) {
        this.policies = policies;
    }

    @Transactional(readOnly = true)
    public VerifyCoverageResponse verify(String insuredNumber, String actCode, LocalDate careDate) {
        InsurancePolicy policy =
                policies.findByInsuredNumber(insuredNumber)
                        .orElseThrow(() -> new InsuranceFaultException(
                                FaultCodeType.INVALID_POLICY, "Unknown insured number"));

        if (!policy.isValidOn(careDate)) {
            throw new InsuranceFaultException(
                    FaultCodeType.INVALID_POLICY, "Policy not valid on the care date");
        }
        // Placeholder rule: acts starting with COS (cosmetic) are not covered
        if (actCode.toUpperCase().startsWith("COS")) {
            throw new InsuranceFaultException(
                    FaultCodeType.COVERAGE_REFUSED, "Act not covered: " + actCode);
        }
        if (policy.remainingCeiling().signum() <= 0) {
            throw new InsuranceFaultException(
                    FaultCodeType.CEILING_EXCEEDED, "Annual ceiling reached");
        }

        VerifyCoverageResponse response = new VerifyCoverageResponse();
        response.setEligible(true);
        response.setMutuelleCode(policy.getMutuelleCode());
        response.setCoverageRate(policy.getCoverageRate());
        response.setRemainingCeiling(policy.remainingCeiling());
        return response;
    }
}