package com.medgrid.billing.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webservices.client.WebServiceTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;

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
            WebServiceTemplateBuilder builder,
            Jaxb2Marshaller insuranceMarshaller,
            @Value("${medgrid.insurance.uri}") String uri) {
        return builder
                .setMarshaller(insuranceMarshaller)
                .setUnmarshaller(insuranceMarshaller)
                .setDefaultUri(uri)
                .setConnectTimeout(Duration.ofSeconds(2))
                .setReadTimeout(Duration.ofSeconds(5))
                .build();
    }
}