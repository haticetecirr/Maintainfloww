package com.maintainflow.config;

import java.util.List;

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
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;
import com.maintainflow.workorder.factory.FaultReportCommand;
import com.maintainflow.workorder.factory.WorkOrderFactory;

/**
 * Loads a few demo fault reports when the work order table is empty, so the review queue,
 * "My reports" and the equipment statuses have data in the demo. Runs after the demo users
 * (order 1) and the demo machines (order 2); turned off by APP_SEED_ENABLED=false.
 */
@Component
@Order(3)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class FaultDemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FaultDemoDataSeeder.class);

    /** Equipment code, reporter, title, description, impact, safety risk, technician (null = still Open). */
    private record DemoFault(String equipment, String reporter, String title, String description,
                             ProductionImpact impact, boolean safetyRisk, String technician) {
    }

    private static final List<DemoFault> FAULTS = List.of(
            new DemoFault("PRS-01", "operator1", "Pres koçu inmiyor",
                    "Hidrolik basınç düşük, koç yarı yolda kalıyor. Üretim durdu.",
                    ProductionImpact.STOPPED, false, null),
            new DemoFault("CNC-03", "operator2", "İş mili sesli çalışıyor",
                    "Yüksek devirde metalik ses var, yüzey kalitesi bozuldu.",
                    ProductionImpact.SLOWED, false, null),
            new DemoFault("KRB-02", "operator3", "Kaynak torcu koruyucu camı kırık",
                    "Cam çatlamış, kıvılcım dışarı sıçrıyor.",
                    ProductionImpact.NO_IMPACT, true, null),
            new DemoFault("KNV-04", "operator4", "Bant kenara kaçıyor",
                    "Konveyör bandı sağa kayıyor, parçalar arada düşüyor.",
                    ProductionImpact.SLOWED, false, null),
            new DemoFault("YRD-02", "operator5", "Aydınlatma lambası yanmıyor",
                    "Ünitenin üstündeki lamba yanmıyor, çalışmaya engel değil.",
                    ProductionImpact.NO_IMPACT, false, null),
            new DemoFault("CNC-01", "operator1", "Soğutma sıvısı kaçağı",
                    "Tezgâhın altında soğutma sıvısı birikiyor.",
                    ProductionImpact.SLOWED, false, "tech1"),
            new DemoFault("KMP-02", "operator6", "Kompresör sık devreye giriyor",
                    "Basınç hızlı düşüyor, hava kaçağı olabilir.",
                    ProductionImpact.NO_IMPACT, false, "tech4"));

    private final WorkOrderRepository workOrderRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final WorkOrderFactory factory;
    private final ApplicationEventPublisher events;

    public FaultDemoDataSeeder(WorkOrderRepository workOrderRepository, EquipmentRepository equipmentRepository,
                               UserRepository userRepository, WorkOrderFactory factory,
                               ApplicationEventPublisher events) {
        this.workOrderRepository = workOrderRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.factory = factory;
        this.events = events;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (workOrderRepository.count() > 0) {
            return;
        }
        int created = 0;
        for (DemoFault f : FAULTS) {
            Equipment equipment = equipmentRepository.findByCode(f.equipment()).orElse(null);
            User reporter = userRepository.findByUsername(f.reporter()).orElse(null);
            if (equipment == null || reporter == null) {
                continue;
            }
            FaultWorkOrder wo = factory.createFaultWorkOrder(
                    new FaultReportCommand(f.title(), f.description(), f.impact(), f.safetyRisk()), equipment, reporter);
            if (f.technician() != null) {
                userRepository.findByUsername(f.technician()).ifPresent(t -> {
                    wo.setAssignedTechnician(t);
                    wo.setStatus(WorkOrderStatus.ASSIGNED);
                });
            }
            workOrderRepository.save(wo);
            // Same event as a real report, so the equipment status is updated (FR-28).
            events.publishEvent(WorkOrderEvent.of(WorkOrderEventType.CREATED, wo, reporter));
            created++;
        }
        log.info("Demo fault reports created: {}", created);
    }
}
