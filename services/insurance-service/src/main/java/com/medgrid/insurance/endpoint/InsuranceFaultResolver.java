package com.medgrid.insurance.endpoint;

import com.medgrid.insurance.exception.InsuranceFaultException;
import com.medgrid.insurance.ws.InsuranceFaultDetail;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import java.util.Locale;
import java.util.UUID;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.server.endpoint.AbstractEndpointExceptionResolver;
import org.springframework.ws.soap.SoapBody;
import org.springframework.ws.soap.SoapFault;
import org.springframework.ws.soap.SoapFaultDetail;
import org.springframework.ws.soap.SoapMessage;

@Component
public class InsuranceFaultResolver extends AbstractEndpointExceptionResolver {

    public InsuranceFaultResolver() {
        setOrder(Ordered.HIGHEST_PRECEDENCE);
    }

    @Override
    protected boolean resolveExceptionInternal(
            MessageContext messageContext, Object endpoint, Exception ex) {
        if (!(ex instanceof InsuranceFaultException fault)) {
            return false;
        }
        SoapBody body = ((SoapMessage) messageContext.getResponse()).getSoapBody();
        SoapFault soapFault = body.addClientOrSenderFault(fault.getMessage(), Locale.ENGLISH);
        SoapFaultDetail detail = soapFault.addFaultDetail();

        InsuranceFaultDetail payload = new InsuranceFaultDetail();
        payload.setCode(fault.getCode());
        payload.setMessage(fault.getMessage());
        payload.setTraceId(UUID.randomUUID().toString());
        try {
            JAXBContext.newInstance(InsuranceFaultDetail.class)
                    .createMarshaller()
                    .marshal(payload, detail.getResult());
        } catch (JAXBException e) {
            throw new IllegalStateException(e);
        }
        return true;
    }
}