package com.medgrid.billing.config;

import com.medgrid.billing.scheduling.PendingInvoiceJob;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class QuartzConfig {

    @Bean
    public JobDetail pendingInvoiceJobDetail() {
        return JobBuilder.newJob(PendingInvoiceJob.class)
                .withIdentity("pendingInvoiceJob")
                .storeDurably()
                .build();
    }

    @Bean
    public Trigger pendingInvoiceTrigger(JobDetail pendingInvoiceJobDetail) {
        return TriggerBuilder.newTrigger()
                .forJob(pendingInvoiceJobDetail)
                .withIdentity("pendingInvoiceTrigger")
                .withSchedule(SimpleScheduleBuilder.simpleSchedule().withIntervalInSeconds(60).repeatForever())
                .build();
    }
}