package com.medgrid.billing.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.transport.http.ClientHttpRequestMessageSender;

@Configuration
public class InsuranceClientConfig {

    @Bean
    public Jaxb2Marshaller insuranceMarshaller() {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();
        marshaller.setContextPath("com.medgrid.billing.insurancews");
        return marshaller;
    }

    @Bean
    public WebServiceTemplate insuranceWebServiceTemplate(
            Jaxb2Marshaller insuranceMarshaller, @Value("${medgrid.insurance.uri}") String uri) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(2000); // ms
        requestFactory.setReadTimeout(5000); // ms

        WebServiceTemplate template = new WebServiceTemplate();
        template.setMarshaller(insuranceMarshaller);
        template.setUnmarshaller(insuranceMarshaller);
        template.setDefaultUri(uri);
        template.setMessageSender(new ClientHttpRequestMessageSender(requestFactory));
        return template;
    }
}