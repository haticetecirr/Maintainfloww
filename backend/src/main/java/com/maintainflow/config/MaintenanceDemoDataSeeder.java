package com.maintainflow.config;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.BiConsumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentRepository;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.PartUsage;
import com.maintainflow.workorder.PlannedWorkOrder;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderSpecifications;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.WorkOrderType;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;
import com.maintainflow.workorder.factory.FaultReportCommand;
import com.maintainflow.workorder.factory.WorkOrderFactory;
import com.maintainflow.workorder.state.TransitionContext;
import com.maintainflow.workorder.state.WorkOrderState;
import com.maintainflow.workorder.state.WorkOrderStateRegistry;

/**
 * Loads demo planned maintenance work orders, so the planned maintenance page, the dashboard and
 * the notifications have data in the demo:
 * <ol>
 *   <li>PRS-05: planned maintenance In Progress, interrupted by an urgent fault on PRS-06 (FR-26),
 *       so it is On Hold and appears in "Postponed maintenance" (FR-27),</li>
 *   <li>KRB-05: assigned but 3 days past its planned date, shown as overdue in red (FR-24),</li>
 *   <li>KMP-04: In Progress today, so the compressor is "Under Maintenance" (FR-28),</li>
 *   <li>KNV-06: completed and waiting for the supervisor; its maintenance dates were updated (FR-25).</li>
 * </ol>
 * Everything goes through the real state classes and events, so the audit log, notifications and
 * equipment status are filled as in normal use. The daily job then creates the Open planned work
 * orders of the machines due within 7 days at start-up (FR-23).
 * Runs after the other demo data (order 1 to 4) and only when there is no planned work order yet;
 * turned off by APP_SEED_ENABLED=false.
 */
@Component
@Order(5)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class MaintenanceDemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceDemoDataSeeder.class);

    private final WorkOrderRepository workOrderRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final WorkOrderFactory factory;
    private final WorkOrderStateRegistry states;
    private final ApplicationEventPublisher events;

    public MaintenanceDemoDataSeeder(WorkOrderRepository workOrderRepository, EquipmentRepository equipmentRepository,
                                     UserRepository userRepository, WorkOrderFactory factory,
                                     WorkOrderStateRegistry states, ApplicationEventPublisher events) {
        this.workOrderRepository = workOrderRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.factory = factory;
        this.states = states;
        this.events = events;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (workOrderRepository.count(WorkOrderSpecifications.hasType(WorkOrderType.PLANNED)) > 0
                || user("supervisor1") == null) {
            return;
        }
        LocalDate today = LocalDate.now();
        int created = 0;

        // 1. Planned maintenance interrupted by an urgent fault (FR-26, FR-27).
        PlannedWorkOrder pm = planned("PRS-05", today, "tech6");
        if (pm != null) {
            act(pm, "tech6", WorkOrderState::start, null);
            pm.updateWorkRecord("Hidrolik yağ seviyesi kontrol edildi, filtre kirli.", null, null, false, List.of());
            FaultWorkOrder urgent = urgentFault("PRS-06", "operator12", "Hidrolik hortum patladı",
                    "Pres altına yağ boşaldı, pres durdu.", "tech6");
            if (urgent != null) {
                pauseFor(pm, urgent);
            }
            created++;
        }

        // 2. Assigned but past its planned date: overdue (FR-24).
        pm = planned("KRB-05", today.minusDays(3), "tech3");
        if (pm != null) {
            created++;
        }

        // 3. In Progress today: the machine is "Under Maintenance" (FR-28).
        pm = planned("KMP-04", today, "tech1");
        if (pm != null) {
            act(pm, "tech1", WorkOrderState::start, null);
            created++;
        }

        // 4. Completed, waiting for the supervisor; the maintenance dates are updated (FR-25).
        pm = planned("KNV-06", today.minusDays(1), "tech4");
        if (pm != null) {
            act(pm, "tech4", WorkOrderState::start, null);
            pm.updateWorkRecord("Bant gerginliği ve rulmanlar kontrol edildi.",
                    "Bant gerdirildi, rulmanlar yağlandı, tahrik zinciri temizlendi.",
                    "Periyodik bakım tamamlandı, hat normal çalışıyor.", false,
                    List.of(new PartUsage("Gres yağı", null, new BigDecimal("0.5"), "kg")));
            act(pm, "tech4", WorkOrderState::complete, null);
            created++;
        }
        log.info("Demo planned maintenance work orders created: {}", created);
    }

    /**
     * A planned work order created like the daily job does (CREATED by the system), with the
     * equipment's next maintenance date set to the planned date, and assigned to the technician.
     */
    private PlannedWorkOrder planned(String equipmentCode, LocalDate plannedDate, String technicianName) {
        Equipment equipment = equipmentRepository.findByCode(equipmentCode).orElse(null);
        User technician = user(technicianName);
        if (equipment == null || technician == null) {
            return null;
        }
        equipment.setNextMaintenanceDate(plannedDate);
        PlannedWorkOrder pm = factory.createPlannedWorkOrder(equipment, plannedDate);
        workOrderRepository.save(pm);
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.CREATED, pm, null, null, pm.getStatus(), null));
        assign(pm, technician);
        return pm;
    }

    /** An urgent fault report (production stopped) assigned to the technician. */
    private FaultWorkOrder urgentFault(String equipmentCode, String reporterName, String title, String description,
                                       String technicianName) {
        Equipment equipment = equipmentRepository.findByCode(equipmentCode).orElse(null);
        User reporter = user(reporterName);
        User technician = user(technicianName);
        if (equipment == null || reporter == null || technician == null) {
            return null;
        }
        FaultWorkOrder wo = factory.createFaultWorkOrder(
                new FaultReportCommand(title, description, ProductionImpact.STOPPED, true), equipment, reporter);
        workOrderRepository.save(wo);
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.CREATED, wo, reporter, null, wo.getStatus(), null));
        assign(wo, technician);
        return wo;
    }

    private void assign(WorkOrder wo, User technician) {
        User supervisor = user("supervisor1");
        states.stateOf(wo.getStatus()).assign(new TransitionContext(wo, supervisor, null, technician));
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.ASSIGNED, wo, supervisor, null, technician, null));
    }

    /** Same as WorkOrderService after the supervisor confirmed the conflict (FR-26). */
    private void pauseFor(PlannedWorkOrder pm, FaultWorkOrder urgent) {
        String reason = "Interrupted by urgent work order #" + urgent.getId();
        act(pm, "supervisor1", WorkOrderState::hold, reason);
        pm.setInterruptedBy(urgent);
    }

    /** One lifecycle action through the state class, followed by its event (Observer). */
    private void act(WorkOrder wo, String username, BiConsumer<WorkOrderState, TransitionContext> action,
                     String reason) {
        User actor = user(username);
        WorkOrderStatus old = wo.getStatus();
        action.accept(states.stateOf(old), TransitionContext.of(wo, actor, reason));
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, wo, actor, old, wo.getStatus(),
                reason));
    }

    private User user(String username) {
        return userRepository.findByUsername(username).orElse(null);
    }
}
