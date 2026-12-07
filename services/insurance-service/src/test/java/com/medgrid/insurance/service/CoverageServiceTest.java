package com.medgrid.insurance.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.medgrid.insurance.domain.InsurancePolicy;
import com.medgrid.insurance.exception.InsuranceFaultException;
import com.medgrid.insurance.repository.InsurancePolicyRepository;
import com.medgrid.insurance.ws.FaultCodeType;
import com.medgrid.insurance.ws.VerifyCoverageResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class CoverageServiceTest {

    private final InsurancePolicyRepository policies = mock(InsurancePolicyRepository.class);
    private final CoverageService service = new CoverageService(policies);
    private final LocalDate today = LocalDate.now();

    private void policy(String consumed, boolean active, LocalDate from, LocalDate to) {
        InsurancePolicy p =
                new InsurancePolicy(
                        "TN-1",
                        "MUT-A",
                        new BigDecimal("0.8000"),
                        new BigDecimal("2000.00"),
                        new BigDecimal(consumed),
                        from,
                        to,
                        active);
        when(policies.findByInsuredNumber("TN-1")).thenReturn(Optional.of(p));
    }

    private void assertFault(ThrowingCallable call, FaultCodeType code) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(
                        InsuranceFaultException.class, e -> assertThat(e.getCode()).isEqualTo(code));
    }

    @Test
    void eligibleInsuredGetsRateAndRemainingCeiling() {
        policy("500.00", true, today.minusYears(1), today.plusYears(1));

        VerifyCoverageResponse r = service.verify("TN-1", "CONS01", today);

        assertThat(r.isEligible()).isTrue();
        assertThat(r.getMutuelleCode()).isEqualTo("MUT-A");
        assertThat(r.getCoverageRate()).isEqualByComparingTo("0.8000");
        assertThat(r.getRemainingCeiling()).isEqualByComparingTo("1500.00");
    }

    @Test
    void unknownInsuredNumberIsInvalidPolicy() {
        when(policies.findByInsuredNumber("NOPE")).thenReturn(Optional.empty());
        assertFault(() -> service.verify("NOPE", "CONS01", today), FaultCodeType.INVALID_POLICY);
    }

    @Test
    void inactivePolicyIsInvalid() {
        policy("0.00", false, today.minusYears(1), today.plusYears(1));
        assertFault(() -> service.verify("TN-1", "CONS01", today), FaultCodeType.INVALID_POLICY);
    }

    @Test
    void careDateOutsideValidityIsInvalid() {
        policy("0.00", true, today.minusYears(1), today.plusYears(1));
        assertFault(
                () -> service.verify("TN-1", "CONS01", today.plusYears(5)), FaultCodeType.INVALID_POLICY);
    }

    @Test
    void cosmeticActIsRefusedWhateverTheCase() {
        policy("0.00", true, today.minusYears(1), today.plusYears(1));
        assertFault(() -> service.verify("TN-1", "cosmetic", today), FaultCodeType.COVERAGE_REFUSED);
    }

    @Test
    void exhaustedCeilingIsRefused() {
        policy("2000.00", true, today.minusYears(1), today.plusYears(1));
        assertFault(() -> service.verify("TN-1", "CONS01", today), FaultCodeType.CEILING_EXCEEDED);
    }
}