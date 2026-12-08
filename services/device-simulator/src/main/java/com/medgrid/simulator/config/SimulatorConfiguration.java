package com.medgrid.simulator.config;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(SimulatorProperties.class)
public class SimulatorConfiguration {

  @Bean(destroyMethod = "shutdownNow")
  public ManagedChannel telemetryChannel(SimulatorProperties properties) {
    return ManagedChannelBuilder.forAddress(
            properties.getTelemetry().getHost(), properties.getTelemetry().getPort())
        .usePlaintext()
        .build();
  }
}
