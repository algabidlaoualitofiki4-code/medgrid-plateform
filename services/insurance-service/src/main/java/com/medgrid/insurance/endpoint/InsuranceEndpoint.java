package com.medgrid.insurance.endpoint;

import static com.medgrid.insurance.config.WebServiceConfig.NAMESPACE;

import com.medgrid.insurance.ws.VerifyCoverageRequest;
import com.medgrid.insurance.ws.VerifyCoverageResponse;
import java.math.BigDecimal;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

@Endpoint
public class InsuranceEndpoint {

    @PayloadRoot(namespace = NAMESPACE, localPart = "VerifyCoverageRequest")
    @ResponsePayload
    public VerifyCoverageResponse verifyCoverage(@RequestPayload VerifyCoverageRequest request) {
        VerifyCoverageResponse response = new VerifyCoverageResponse();
        response.setEligible(true);
        response.setMutuelleCode("STUB");
        response.setCoverageRate(new BigDecimal("0.70"));
        response.setRemainingCeiling(new BigDecimal("1000.00"));
        return response;
    }
}