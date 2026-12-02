package com.medgrid.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MedgridGatewayApplication {
  public static void main(String[] args) {
    SpringApplication.run(MedgridGatewayApplication.class, args);
  }
}
