package com.maintainflow.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on Spring's @Scheduled jobs (SDD Section 2.5): the daily planned maintenance job at 06:00
 * (FR-23, FR-24). No external scheduler is needed. APP_SCHEDULER_ENABLED=false turns it off.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
