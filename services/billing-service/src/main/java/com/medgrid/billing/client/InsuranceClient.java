package com.medgrid.billing.client;

import com.medgrid.billing.exception.InsuranceRejectedException;
import com.medgrid.billing.exception.InsuranceUnavailableException;
import com.medgrid.billing.insurancews.CloseClaimRequest;
import com.medgrid.billing.insurancews.CloseClaimResponse;
import com.medgrid.billing.insurancews.GetClaimStatusRequest;
import com.medgrid.billing.insurancews.GetClaimStatusResponse;
import com.medgrid.billing.insurancews.InsuranceFaultDetail;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.math.BigDecimal;
import org.springframework.oxm.XmlMappingException;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.WebServiceIOException;
import org.springframework.ws.client.WebServiceTransportException;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.soap.SoapFaultDetail;
import org.springframework.ws.soap.SoapFaultDetailElement;
import org.springframework.ws.soap.client.SoapFaultClientException;

/**
 * SOAP client for insurance-service. Business faults become InsuranceRejectedException (ignored
 * by the circuit breaker); network problems become InsuranceUnavailableException (counted).
 */
@Component
public class InsuranceClient {

    private final WebServiceTemplate template;
    private final Jaxb2Marshaller marshaller;

    public InsuranceClient(WebServiceTemplate template, Jaxb2Marshaller marshaller) {
        this.template = template;
        this.marshaller = marshaller;
    }

    /** Closes the claim and returns the amount covered by the mutuelle. */
    @CircuitBreaker(name = "insurance")
    public BigDecimal closeClaim(String claimNumber, BigDecimal finalAmount) {
        CloseClaimRequest request = new CloseClaimRequest();
        request.setClaimNumber(claimNumber);
        request.setFinalAmount(finalAmount);
        CloseClaimResponse response = call(request);
        return response.getFinalCoveredAmount();
    }

    /** Amount already reimbursed on a claim (used when the claim was already closed). */
    @CircuitBreaker(name = "insurance")
    public BigDecimal reimbursedAmount(String claimNumber) {
        GetClaimStatusRequest request = new GetClaimStatusRequest();
        request.setClaimNumber(claimNumber);
        GetClaimStatusResponse response = call(request);
        return response.getReimbursedAmount();
    }

    private <T> T call(Object request) {
        try {
            @SuppressWarnings("unchecked")
            T response = (T) template.marshalSendAndReceive(request);
            return response;
        } catch (SoapFaultClientException e) {
            throw translate(e);
        } catch (WebServiceIOException | WebServiceTransportException e) {
            throw new InsuranceUnavailableException("Insurance service unreachable", e);
        }
    }

    private RuntimeException translate(SoapFaultClientException e) {
        SoapFaultDetail detail = e.getSoapFault().getFaultDetail();
        if (detail != null && detail.getDetailEntries().hasNext()) {
            SoapFaultDetailElement element = detail.getDetailEntries().next();
            try {
                Object payload = marshaller.unmarshal(element.getSource());
                if (payload instanceof InsuranceFaultDetail fault && fault.getCode() != null) {
                    return new InsuranceRejectedException(fault.getCode().name(), fault.getMessage());
                }
            } catch (XmlMappingException ignored) {
                // falls through to "unavailable": we could not understand the fault
            }
        }
        return new InsuranceUnavailableException("Unexpected SOAP fault: " + e.getMessage(), e);
    }
}