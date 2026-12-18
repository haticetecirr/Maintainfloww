package com.maintainflow.config;

import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.equipment.EquipmentRepository;

/**
 * Loads the 45 demo machines of the factory when the equipment table is empty
 * (SRS Section 3: 12 CNC machines, 8 presses, 6 welding robots, 4 compressors,
 * 10 conveyor lines and 5 auxiliary units). Turned off together with the demo users
 * by APP_SEED_ENABLED=false.
 */
@Component
@Order(2)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class EquipmentDemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EquipmentDemoDataSeeder.class);

    /** Category, code prefix, name, count, location, interval in days, brand, model, critical codes. */
    private record Group(EquipmentCategory category, String prefix, String name, int count, String location,
                         int intervalDays, String brand, String model, List<Integer> critical) {
    }

    private static final List<Group> GROUPS = List.of(
            new Group(EquipmentCategory.CNC, "CNC", "CNC Torna / İşleme Merkezi", 12, "Talaşlı İmalat Holü",
                    60, "Mazak", "QTN-200", List.of(1, 2, 7)),
            new Group(EquipmentCategory.PRESS, "PRS", "Hidrolik Pres", 8, "Pres Holü",
                    45, "Ermaksan", "HPM-250", List.of(1, 2)),
            new Group(EquipmentCategory.WELDING_ROBOT, "KRB", "Kaynak Robotu", 6, "Kaynak Hattı",
                    30, "Fanuc", "ARC Mate 100", List.of(1, 3)),
            new Group(EquipmentCategory.COMPRESSOR, "KMP", "Vidalı Kompresör", 4, "Kompresör Odası",
                    90, "Atlas Copco", "GA 37", List.of(1)),
            new Group(EquipmentCategory.CONVEYOR, "KNV", "Konveyör Hattı", 10, "Montaj Holü",
                    120, "Dorner", "3200", List.of()),
            new Group(EquipmentCategory.AUXILIARY, "YRD", "Yardımcı Ünite", 5, "Bakım Atölyesi",
                    180, "Bosch", "AUX", List.of()));

    private final EquipmentRepository equipmentRepository;

    public EquipmentDemoDataSeeder(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (equipmentRepository.count() > 0) {
            return;
        }
        LocalDate today = LocalDate.now();
        int n = 0;
        for (Group g : GROUPS) {
            for (int i = 1; i <= g.count(); i++) {
                n++;
                String code = String.format("%s-%02d", g.prefix(), i);
                Criticality criticality = g.critical().contains(i) ? Criticality.CRITICAL : Criticality.NORMAL;
                Equipment e = new Equipment(code, g.name() + " " + i, g.category(), g.location(),
                        criticality, g.intervalDays());
                e.setBrand(g.brand());
                e.setModel(g.model());
                e.setSerialNumber(String.format("SN-%s-%04d", g.prefix(), 1000 + n));
                // Spread the last maintenance dates so that some machines are due soon.
                LocalDate last = today.minusDays((n * 7L) % g.intervalDays() + 1);
                e.setLastMaintenanceDate(last);
                e.setNextMaintenanceDate(last.plusDays(g.intervalDays()));
                equipmentRepository.save(e);
            }
        }
        log.info("Demo equipment created: {} machines", n);
    }
}
