package com.maintainflow.workorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.workorder.factory.FaultReportCommand;
import com.maintainflow.workorder.factory.WorkOrderFactory;
import com.maintainflow.workorder.priority.ImpactBasedPriorityStrategy;
import com.maintainflow.workorder.priority.PriorityStrategy;

/**
 * FR-7, FR-11, FR-23: the Factory always returns a valid new work order (SDD Section 5.4).
 */
class WorkOrderFactoryTest {

    private final Equipment critical = new Equipment("CNC-01", "CNC Torna 1", EquipmentCategory.CNC, "Hol A",
            Criticality.CRITICAL, 60);
    private final User operator = new User("operator1", "hash", "Ahmet Yılmaz", Role.OPERATOR, null);

    @Test
    void faultWorkOrderStartsOpenWithSuggestedPriorityAndTargetDate() {  // TC-FR-11-1, TC-FR-7-1
        WorkOrderFactory factory = new WorkOrderFactory(new ImpactBasedPriorityStrategy());

        FaultWorkOrder wo = factory.createFaultWorkOrder(
                new FaultReportCommand("  Yağ kaçağı ", " Tezgâhın altında yağ var ", ProductionImpact.SLOWED, false),
                critical, operator);

        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.OPEN);
        assertThat(wo.getType()).isEqualTo(WorkOrderType.FAULT);
        assertThat(wo.getPriority()).isEqualTo(Priority.HIGH);
        assertThat(wo.getTargetDate()).isEqualTo(wo.getCreatedAt().plusDays(3));
        assertThat(wo.getReporter()).isSameAs(operator);
        assertThat(wo.getCreatedAt()).isNotNull();
        assertThat(wo.getTitle()).isEqualTo("Yağ kaçağı");
        assertThat(wo.getDescription()).isEqualTo("Tezgâhın altında yağ var");
        assertThat(wo.getAssignedTechnician()).isNull();
    }

    @Test
    void factoryDependsOnlyOnTheStrategyInterface() {  // Strategy can be replaced (SDD 5.3)
        PriorityStrategy strategy = mock(PriorityStrategy.class);
        LocalDateTime target = LocalDateTime.of(2030, 1, 1, 0, 0);
        when(strategy.suggest(ProductionImpact.NO_IMPACT, false, Criticality.CRITICAL)).thenReturn(Priority.URGENT);
        when(strategy.targetDate(eq(Priority.URGENT), any())).thenReturn(target);

        FaultWorkOrder wo = new WorkOrderFactory(strategy).createFaultWorkOrder(
                new FaultReportCommand("Başlık", "Açıklama", ProductionImpact.NO_IMPACT, false), critical, operator);

        assertThat(wo.getPriority()).isEqualTo(Priority.URGENT);
        assertThat(wo.getTargetDate()).isEqualTo(target);
    }

    @Test
    void plannedWorkOrderStartsOpenWithMediumPriorityAndPlannedDate() {  // TC-FR-23-1
        LocalDate due = LocalDate.of(2027, 1, 10);

        PlannedWorkOrder wo = new WorkOrderFactory(new ImpactBasedPriorityStrategy())
                .createPlannedWorkOrder(critical, due);

        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.OPEN);
        assertThat(wo.getPriority()).isEqualTo(Priority.MEDIUM);
        assertThat(wo.getPlannedDate()).isEqualTo(due);
        assertThat(wo.getOriginalPlannedDate()).isEqualTo(due);
        assertThat(wo.getTargetDate().toLocalDate()).isEqualTo(due);
    }
}
