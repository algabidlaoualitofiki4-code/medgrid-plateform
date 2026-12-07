package com.medgrid.admission.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables @Scheduled for the OutboxPublisher relay. */
@Configuration
@EnableScheduling
public class SchedulerConfig {}
