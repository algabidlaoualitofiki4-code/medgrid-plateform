package com.medgrid.insurance.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
import java.time.LocalDate;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class ClaimServiceTest {

    private final InsurancePolicyRepository policies = mock(InsurancePolicyRepository.class);
    private final ClaimRepository claims = mock(ClaimRepository.class);
    private final ClaimService service = new ClaimService(policies, claims);
    private final LocalDate today = LocalDate.now();

    private InsurancePolicy policy(String consumed) {
        InsurancePolicy p =
                new InsurancePolicy(
                        "TN-1",
                        "MUT-A",
                        new BigDecimal("0.8000"),
                        new BigDecimal("2000.00"),
                        new BigDecimal(consumed),
                        today.minusYears(1),
                        today.plusYears(1),
                        true);
        when(policies.findByInsuredNumber("TN-1")).thenReturn(Optional.of(p));
        when(policies.findForUpdate("TN-1")).thenReturn(Optional.of(p));
        return p;
    }

    private Claim claim() {
        Claim c =
                new Claim(
                        "CLM-1",
                        "APR-1",
                        "TN-1",
                        "CONS01",
                        new BigDecimal("100.00"),
                        new BigDecimal("80.00"));
        when(claims.findByClaimNumber("CLM-1")).thenReturn(Optional.of(c));
        return c;
    }

    private void assertFault(ThrowingCallable call, FaultCodeType code) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(
                        InsuranceFaultException.class, e -> assertThat(e.getCode()).isEqualTo(code));
    }

    @Test
    void preApprovalCoversTheRatePartOfTheEstimate() {
        policy("0.00");
        when(claims.save(any(Claim.class))).thenAnswer(i -> i.getArgument(0));

        RequestPreApprovalResponse r =
                service.preApprove("TN-1", "CONS01", new BigDecimal("100.00"));

        assertThat(r.getCoveredAmount()).isEqualByComparingTo("80.00");
        assertThat(r.getClaimNumber()).startsWith("CLM-");
        assertThat(r.getApprovalNumber()).startsWith("APR-");
    }

    @Test
    void coveredAmountIsRoundedHalfUp() {
        policy("0.00");
        when(claims.save(any(Claim.class))).thenAnswer(i -> i.getArgument(0));

        // 33.33 x 0.8 = 26.664 -> 26.66
        RequestPreApprovalResponse r = service.preApprove("TN-1", "CONS01", new BigDecimal("33.33"));

        assertThat(r.getCoveredAmount()).isEqualByComparingTo("26.66");
    }

    @Test
    void coveredAmountIsCappedByTheRemainingCeiling() {
        policy("1950.00"); // 50.00 left
        when(claims.save(any(Claim.class))).thenAnswer(i -> i.getArgument(0));

        RequestPreApprovalResponse r =
                service.preApprove("TN-1", "CONS01", new BigDecimal("100.00"));

        assertThat(r.getCoveredAmount()).isEqualByComparingTo("50.00");
    }

    @Test
    void nonPositiveEstimateIsRejected() {
        assertFault(
                () -> service.preApprove("TN-1", "CONS01", BigDecimal.ZERO), FaultCodeType.INVALID_CLAIM);
    }

    @Test
    void closingConsumesTheCeilingAndClosesTheClaim() {
        InsurancePolicy p = policy("0.00");
        Claim c = claim();

        CloseClaimResponse r = service.close("CLM-1", new BigDecimal("120.00"));

        assertThat(r.isConfirmed()).isTrue();
        assertThat(r.getFinalCoveredAmount()).isEqualByComparingTo("96.00");
        assertThat(p.getConsumedAmount()).isEqualByComparingTo("96.00");
        assertThat(c.getStatus()).isEqualTo(Claim.Status.CLOSED);
        assertThat(c.getReimbursedAmount()).isEqualByComparingTo("96.00");
    }

    @Test
    void closingTwiceIsRejected() {
        policy("0.00");
        claim();
        service.close("CLM-1", new BigDecimal("120.00"));

        assertFault(
                () -> service.close("CLM-1", new BigDecimal("120.00")), FaultCodeType.CLAIM_ALREADY_CLOSED);
    }

    @Test
    void unknownClaimIsInvalid() {
        when(claims.findByClaimNumber("NOPE")).thenReturn(Optional.empty());
        assertFault(() -> service.status("NOPE"), FaultCodeType.INVALID_CLAIM);
    }

    @Test
    void statusReportsTheReimbursedAmount() {
        policy("0.00");
        claim();
        service.close("CLM-1", new BigDecimal("100.00"));

        GetClaimStatusResponse r = service.status("CLM-1");

        assertThat(r.getStatus()).isEqualTo("CLOSED");
        assertThat(r.getReimbursedAmount()).isEqualByComparingTo("80.00");
    }
}