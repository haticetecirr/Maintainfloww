package com.maintainflow.config;

import java.math.BigDecimal;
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
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrder;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;
import com.maintainflow.workorder.factory.FaultReportCommand;
import com.maintainflow.workorder.factory.WorkOrderFactory;
import com.maintainflow.workorder.state.TransitionContext;
import com.maintainflow.workorder.state.WorkOrderState;
import com.maintainflow.workorder.state.WorkOrderStateRegistry;

/**
 * Loads demo work orders in every lifecycle status (In Progress, On Hold, Completed, Closed and a
 * reopened one), so "İşlerim", the supervisor's "İş emirleri" page and the history have data in the
 * demo. The work orders go through the real state classes and publish the real events, so the audit
 * log and the equipment status are filled exactly as in normal use.
 * <p>
 * Runs after the demo users, machines and fault reports (order 1 to 3) and only when no work order
 * has reached In Progress yet; turned off by APP_SEED_ENABLED=false.
 */
@Component
@Order(4)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class LifecycleDemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LifecycleDemoDataSeeder.class);

    private final WorkOrderRepository workOrderRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final WorkOrderFactory factory;
    private final WorkOrderStateRegistry states;
    private final ApplicationEventPublisher events;

    public LifecycleDemoDataSeeder(WorkOrderRepository workOrderRepository, EquipmentRepository equipmentRepository,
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
        if (workOrderRepository.countByStatusIn(List.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ON_HOLD,
                WorkOrderStatus.COMPLETED, WorkOrderStatus.CLOSED)) > 0) {
            return;
        }
        User supervisor = user("supervisor1");
        if (supervisor == null) {
            return;
        }
        int created = 0;

        // 1. In Progress: the technician has started and saved a draft.
        WorkOrder wo = report("CNC-02", "operator7", "Ayna sıkmıyor",
                "Hidrolik ayna parçayı tutmuyor, basınç göstergesi düşük.", ProductionImpact.STOPPED, "tech2");
        if (wo != null) {
            act(wo, "tech2", WorkOrderState::start, null);
            wo.updateWorkRecord("Ayna silindirinde yağ kaçağı var.", null, null, false, List.of());
            created++;
        }

        // 2. On Hold: waiting for a spare part.
        wo = report("PRS-03", "operator8", "Pres emniyet perdesi hata veriyor",
                "Işık perdesi ara ara devreye giriyor, pres duruyor.", ProductionImpact.SLOWED, "tech5");
        if (wo != null) {
            act(wo, "tech5", WorkOrderState::start, null);
            act(wo, "tech5", WorkOrderState::hold, "Yedek alıcı sensör sipariş edildi, parça bekleniyor");
            created++;
        }

        // 3. Completed: waiting for the supervisor's check.
        wo = report("KNV-02", "operator9", "Bant motoru ısınıyor",
                "Motor gövdesi çok sıcak, yanık kokusu var.", ProductionImpact.SLOWED, "tech4");
        if (wo != null) {
            act(wo, "tech4", WorkOrderState::start, null);
            wo.updateWorkRecord("Fan kapağı tozla tıkanmış, motor havasız kalmış.",
                    "Fan kapağı temizlendi, rulmanlar yağlandı, akım ölçüldü (normal).",
                    "Motor 30 dakika izlendi, sıcaklık normal.", false,
                    List.of(new PartUsage("Rulman 6204", "RLM-6204", new BigDecimal("2"), "adet"),
                            new PartUsage("Gres yağı", null, new BigDecimal("0.25"), "kg")));
            act(wo, "tech4", WorkOrderState::complete, null);
            created++;
        }

        // 4. Closed: checked and closed by the supervisor.
        wo = report("KRB-04", "operator10", "Torç kablosu ezilmiş",
                "Kablo kılıfı ezilmiş, ara ara ark kopuyor.", ProductionImpact.SLOWED, "tech3");
        if (wo != null) {
            act(wo, "tech3", WorkOrderState::start, null);
            wo.updateWorkRecord("Torç kablosu 40 cm boyunca ezilmiş.", "Kablo yenisiyle değiştirildi.",
                    "Deneme kaynağı yapıldı, sorun yok.", false,
                    List.of(new PartUsage("Torç kablosu", "TRC-3M", new BigDecimal("1"), "adet")));
            act(wo, "tech3", WorkOrderState::complete, null);
            act(wo, "supervisor1", WorkOrderState::close, null);
            created++;
        }

        // 5. Reopened: closed, then the problem came back (FR-18).
        wo = report("KMP-03", "operator11", "Kompresör basınç yapmıyor",
                "Basınç 5 barın üstüne çıkmıyor.", ProductionImpact.SLOWED, "tech1");
        if (wo != null) {
            act(wo, "tech1", WorkOrderState::start, null);
            wo.updateWorkRecord("Emiş filtresi tıkalı.", "Emiş filtresi değiştirildi.",
                    "Basınç 7 bara çıktı.", false,
                    List.of(new PartUsage("Emiş filtresi", "FLT-GA37", new BigDecimal("1"), "adet")));
            act(wo, "tech1", WorkOrderState::complete, null);
            act(wo, "supervisor1", WorkOrderState::close, null);
            act(wo, "supervisor1", WorkOrderState::reopen, "Basınç iki gün sonra yine 5 bara düştü");
            created++;
        }
        log.info("Demo lifecycle work orders created: {}", created);
    }

    /** A fault report assigned to a technician, with the same events as a real report and assignment. */
    private WorkOrder report(String equipmentCode, String reporterName, String title, String description,
                             ProductionImpact impact, String technicianName) {
        Equipment equipment = equipmentRepository.findByCode(equipmentCode).orElse(null);
        User reporter = user(reporterName);
        User technician = user(technicianName);
        if (equipment == null || reporter == null || technician == null) {
            return null;
        }
        FaultWorkOrder wo = factory.createFaultWorkOrder(
                new FaultReportCommand(title, description, impact, false), equipment, reporter);
        workOrderRepository.save(wo);
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.CREATED, wo, reporter, null, wo.getStatus(), null));
        User supervisor = user("supervisor1");
        states.stateOf(wo.getStatus()).assign(new TransitionContext(wo, supervisor, null, technician));
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.ASSIGNED, wo, supervisor, null, technician, null));
        return wo;
    }

    /** One lifecycle action through the state class, followed by its event (Observer). */
    private void act(WorkOrder wo, String username, BiConsumer<WorkOrderState, TransitionContext> action,
                     String reason) {
        User actor = user(username);
        WorkOrderStatus old = wo.getStatus();
        action.accept(states.stateOf(old), TransitionContext.of(wo, actor, reason));
        WorkOrderEventType type = old == WorkOrderStatus.CLOSED
                ? WorkOrderEventType.REOPENED : WorkOrderEventType.STATUS_CHANGED;
        events.publishEvent(new WorkOrderEvent(type, wo, actor, old, wo.getStatus(), reason));
    }

    private User user(String username) {
        return userRepository.findByUsername(username).orElse(null);
    }
}
