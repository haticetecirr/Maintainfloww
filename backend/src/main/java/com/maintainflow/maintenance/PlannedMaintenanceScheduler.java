package com.maintainflow.maintenance;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The daily job of UC-11 (SDD Section 6.2): every day at 06:00 and once when the application
 * starts (after the demo data), it creates the planned work orders that are due within 7 days
 * (FR-23) and sends the "target date passed" notifications (FR-24).
 * Turned off with APP_SCHEDULER_ENABLED=false (the integration tests do this and call the service).
 */
@Component
@Order(10)
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class PlannedMaintenanceScheduler implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PlannedMaintenanceScheduler.class);

    private final PlannedMaintenanceService maintenanceService;

    public PlannedMaintenanceScheduler(PlannedMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    /** At start-up, so the demo shows the reminders at once. */
    @Override
    public void run(ApplicationArguments args) {
        runDailyJobs();
    }

    @Scheduled(cron = "${app.scheduler.cron:0 0 6 * * *}")
    public void runDailyJobs() {
        int created = maintenanceService.createDuePlannedWorkOrders(LocalDate.now());
        int overdue = maintenanceService.notifyOverdue(LocalDateTime.now());
        log.info("Planned maintenance job: {} planned work orders created, {} overdue work orders notified",
                created, overdue);
    }
}
