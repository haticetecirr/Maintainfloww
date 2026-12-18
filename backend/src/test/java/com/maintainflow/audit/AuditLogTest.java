package com.maintainflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.maintainflow.equipment.Criticality;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentCategory;
import com.maintainflow.user.Role;
import com.maintainflow.user.Specialty;
import com.maintainflow.user.User;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.Priority;
import com.maintainflow.workorder.ProductionImpact;
import com.maintainflow.workorder.WorkOrderStatus;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;

/** FR-32 and FR-33: what an audit record contains and that it cannot be changed or deleted. */
class AuditLogTest {

    private final User supervisor = new User("supervisor1", "hash", "Serkan Uçar", Role.SUPERVISOR, null);
    private final User technician = new User("tech1", "hash", "Cem Yavuz", Role.TECHNICIAN, Specialty.MECHANICAL);
    private final FaultWorkOrder wo = new FaultWorkOrder(
            new Equipment("CNC-01", "CNC", EquipmentCategory.CNC, "Hol", Criticality.CRITICAL, 60),
            new User("operator1", "hash", "Ahmet Yılmaz", Role.OPERATOR, null),
            "Arıza", "Açıklama", ProductionImpact.STOPPED, false);

    @Test
    void recordKeepsUserTimeOldNewValueAndReason() {  // TC-FR-32-3
        LocalDateTime now = LocalDateTime.of(2026, 12, 18, 10, 30);
        AuditLog log = AuditLog.from(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, wo, technician,
                WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ON_HOLD, "Parça bekleniyor"), now);

        assertThat(log.getWorkOrder()).isSameAs(wo);
        assertThat(log.getChangedBy()).isSameAs(technician);
        assertThat(log.getAction()).isEqualTo(WorkOrderEventType.STATUS_CHANGED);
        assertThat(log.getTimestamp()).isEqualTo(now);
        assertThat(log.getOldValue()).isEqualTo("IN_PROGRESS");
        assertThat(log.getNewValue()).isEqualTo("ON_HOLD");
        assertThat(log.getReason()).isEqualTo("Parça bekleniyor");
    }

    @Test
    void valuesAreStoredAsText() {  // TC-FR-32-4
        assertThat(AuditLog.text(null)).isNull();
        assertThat(AuditLog.text(technician)).isEqualTo("Cem Yavuz");
        assertThat(AuditLog.text(Priority.URGENT)).isEqualTo("URGENT");
        assertThat(AuditLog.text(LocalDate.of(2026, 12, 24))).isEqualTo("2026-12-24");
    }

    @Test
    void listenerWritesOneRecordPerEventExceptTargetDatePassed() {  // TC-FR-32-5
        AuditLogRepository repository = mock(AuditLogRepository.class);
        AuditLogListener listener = new AuditLogListener(repository);

        listener.on(new WorkOrderEvent(WorkOrderEventType.REASSIGNED, wo, supervisor, technician,
                new User("tech4", "hash", "Gökhan Ateş", Role.TECHNICIAN, Specialty.ELECTRICAL), "İzinli"));
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getOldValue()).isEqualTo("Cem Yavuz");
        assertThat(captor.getValue().getNewValue()).isEqualTo("Gökhan Ateş");

        AuditLogRepository other = mock(AuditLogRepository.class);
        new AuditLogListener(other).on(WorkOrderEvent.of(WorkOrderEventType.TARGET_DATE_PASSED, wo, null));
        verify(other, never()).save(any());
    }

    @Test
    void repositoryOffersNoUpdateOrDelete() {  // TC-FR-33-1
        String[] names = Arrays.stream(AuditLogRepository.class.getMethods()).map(Method::getName).toArray(String[]::new);
        assertThat(names).containsExactlyInAnyOrder("save", "findByWorkOrderIdOrderByTimestampAscIdAsc",
                "countByWorkOrderId");
    }

    @Test
    void entityHasNoSetters() {  // TC-FR-33-2
        assertThat(Arrays.stream(AuditLog.class.getMethods()).map(Method::getName))
                .noneMatch(name -> name.startsWith("set"));
        assertThat(AuditLog.class.isAnnotationPresent(org.hibernate.annotations.Immutable.class)).isTrue();
    }
}
