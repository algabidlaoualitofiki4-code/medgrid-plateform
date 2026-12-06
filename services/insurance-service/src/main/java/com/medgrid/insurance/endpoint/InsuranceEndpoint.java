package com.medgrid.insurance.endpoint;

import static com.medgrid.insurance.config.WebServiceConfig.NAMESPACE;

import com.medgrid.insurance.service.ClaimService;
import com.medgrid.insurance.service.CoverageService;
import com.medgrid.insurance.ws.CloseClaimRequest;
import com.medgrid.insurance.ws.CloseClaimResponse;
import com.medgrid.insurance.ws.GetClaimStatusRequest;
import com.medgrid.insurance.ws.GetClaimStatusResponse;
import com.medgrid.insurance.ws.RequestPreApprovalRequest;
import com.medgrid.insurance.ws.RequestPreApprovalResponse;
import com.medgrid.insurance.ws.VerifyCoverageRequest;
import com.medgrid.insurance.ws.VerifyCoverageResponse;
import java.time.LocalDate;
import javax.xml.datatype.XMLGregorianCalendar;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

@Endpoint
public class InsuranceEndpoint {

    private final CoverageService coverageService;
    private final ClaimService claimService;

    public InsuranceEndpoint(CoverageService coverageService, ClaimService claimService) {
        this.coverageService = coverageService;
        this.claimService = claimService;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "VerifyCoverageRequest")
    @ResponsePayload
    public VerifyCoverageResponse verifyCoverage(@RequestPayload VerifyCoverageRequest request) {
        XMLGregorianCalendar d = request.getCareDate();
        LocalDate careDate = LocalDate.of(d.getYear(), d.getMonth(), d.getDay());
        return coverageService.verify(request.getInsuredNumber(), request.getActCode(), careDate);
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "RequestPreApprovalRequest")
    @ResponsePayload
    public RequestPreApprovalResponse requestPreApproval(
            @RequestPayload RequestPreApprovalRequest request) {
        return claimService.preApprove(
                request.getInsuredNumber(), request.getActCode(), request.getEstimatedAmount());
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "GetClaimStatusRequest")
    @ResponsePayload
    public GetClaimStatusResponse getClaimStatus(@RequestPayload GetClaimStatusRequest request) {
        return claimService.status(request.getClaimNumber());
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "CloseClaimRequest")
    @ResponsePayload
    public CloseClaimResponse closeClaim(@RequestPayload CloseClaimRequest request) {
        return claimService.close(request.getClaimNumber(), request.getFinalAmount());
    }
}