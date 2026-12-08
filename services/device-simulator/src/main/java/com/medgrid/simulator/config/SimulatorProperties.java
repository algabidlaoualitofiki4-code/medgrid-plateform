package com.medgrid.simulator.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "simulator")
public class SimulatorProperties {

  @Min(1)
  @Max(100_000)
  private int maxRatePerSecond = 2_000;

  @Min(1)
  private int defaultRatePerSecond = 200;

  @Min(1)
  private int defaultDurationSeconds = 60;

  @Min(1)
  private int maxDurationSeconds = 3_600;

  @Valid private final Telemetry telemetry = new Telemetry();

  public int getMaxRatePerSecond() {
    return maxRatePerSecond;
  }

  public void setMaxRatePerSecond(int maxRatePerSecond) {
    this.maxRatePerSecond = maxRatePerSecond;
  }

  public int getDefaultRatePerSecond() {
    return defaultRatePerSecond;
  }

  public void setDefaultRatePerSecond(int defaultRatePerSecond) {
    this.defaultRatePerSecond = defaultRatePerSecond;
  }

  public int getDefaultDurationSeconds() {
    return defaultDurationSeconds;
  }

  public void setDefaultDurationSeconds(int defaultDurationSeconds) {
    this.defaultDurationSeconds = defaultDurationSeconds;
  }

  public int getMaxDurationSeconds() {
    return maxDurationSeconds;
  }

  public void setMaxDurationSeconds(int maxDurationSeconds) {
    this.maxDurationSeconds = maxDurationSeconds;
  }

  public Telemetry getTelemetry() {
    return telemetry;
  }

  public static class Telemetry {
    private String host = "localhost";

    @Min(1)
    @Max(65_535)
    private int port = 9090;

    private Duration deadline = Duration.ofSeconds(5);

    public String getHost() {
      return host;
    }

    public void setHost(String host) {
      this.host = host;
    }

    public int getPort() {
      return port;
    }

    public void setPort(int port) {
      this.port = port;
    }

    public Duration getDeadline() {
      return deadline;
    }

    public void setDeadline(Duration deadline) {
      this.deadline = deadline;
    }
  }
}
