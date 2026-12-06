package com.medgrid.insurance.endpoint;

import static com.medgrid.insurance.config.WebServiceConfig.NAMESPACE;

import com.medgrid.insurance.service.CoverageService;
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

    public InsuranceEndpoint(CoverageService coverageService) {
        this.coverageService = coverageService;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "VerifyCoverageRequest")
    @ResponsePayload
    public VerifyCoverageResponse verifyCoverage(@RequestPayload VerifyCoverageRequest request) {
        XMLGregorianCalendar d = request.getCareDate();
        LocalDate careDate = LocalDate.of(d.getYear(), d.getMonth(), d.getDay());
        return coverageService.verify(request.getInsuredNumber(), request.getActCode(), careDate);
    }
}