package com.maintainflow.equipment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.maintainflow.common.exception.NotFoundException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.equipment.dto.EquipmentRequest;
import com.maintainflow.equipment.dto.EquipmentResponse;
import com.maintainflow.workorder.FaultWorkOrder;
import com.maintainflow.workorder.ProductionImpact;

/**
 * Unit tests of the equipment register rules (FR-3, FR-4, FR-22, FR-31, NFR-11) without a database.
 */
@ExtendWith(MockitoExtension.class)
class EquipmentServiceTest {

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private EquipmentWorkOrderRepository workOrderRepository;

    private EquipmentService service;

    @BeforeEach
    void setUp() {
        service = new EquipmentService(equipmentRepository, workOrderRepository, new RepeatedFailureDetector());
    }

    private static EquipmentRequest request(String code, LocalDate last, LocalDate next) {
        return new EquipmentRequest(code, "CNC Torna 1", EquipmentCategory.CNC, "Hol A", "Mazak", "QTN",
                "SN-1", Criticality.NORMAL, 30, last, next);
    }

    private static Equipment equipment(long id, String code) {
        Equipment e = new Equipment(code, "Makine", EquipmentCategory.CNC, "Hol A", Criticality.NORMAL, 30);
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    @Test
    void createStoresCodeInUpperCaseAndStartsRunningAndActive() {  // TC-FR-3-1
        when(equipmentRepository.existsByCode("CNC-01")).thenReturn(false);
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(inv -> inv.getArgument(0));

        EquipmentResponse response = service.create(request("  cnc-01 ", null, null));

        assertThat(response.code()).isEqualTo("CNC-01");
        assertThat(response.status()).isEqualTo(EquipmentStatus.RUNNING);
        assertThat(response.active()).isTrue();
        assertThat(response.brand()).isEqualTo("Mazak");
    }

    @Test
    void duplicateCodeIsRefused() {  // TC-FR-3-2
        when(equipmentRepository.existsByCode("CNC-01")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("cnc-01", null, null)))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getField()).isEqualTo("code"));
        verify(equipmentRepository, never()).save(any());
    }

    @Test
    void nextMaintenanceDateIsLastPlusInterval() {  // TC-FR-22-1
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(inv -> inv.getArgument(0));
        LocalDate last = LocalDate.now().minusDays(10);

        EquipmentResponse response = service.create(request("CNC-02", last, null));

        assertThat(response.nextMaintenanceDate()).isEqualTo(last.plusDays(30));
    }

    @Test
    void withoutLastDateNextDateIsCountedFromToday() {  // TC-FR-22-2
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(inv -> inv.getArgument(0));

        EquipmentResponse response = service.create(request("CNC-03", null, null));

        assertThat(response.nextMaintenanceDate()).isEqualTo(LocalDate.now().plusDays(30));
    }

    @Test
    void nextDateBeforeLastDateIsRefused() {  // TC-FR-3-3
        LocalDate last = LocalDate.now().minusDays(5);
        assertThatThrownBy(() -> service.create(request("CNC-04", last, last.minusDays(1))))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getRule()).isEqualTo("BeforeLast"));
    }

    @Test
    void lastMaintenanceDateInTheFutureIsRefused() {  // TC-FR-3-4
        assertThatThrownBy(() -> service.create(request("CNC-05", LocalDate.now().plusDays(1), null)))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getField()).isEqualTo("lastMaintenanceDate"));
    }

    @Test
    void updateChangesFieldsButNeverTheStatus() {  // TC-FR-3-5, TC-FR-28-9
        Equipment existing = equipment(1L, "CNC-01");
        existing.setStatus(EquipmentStatus.OUT_OF_ORDER);
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(existing));

        EquipmentResponse response = service.update(1L, new EquipmentRequest("CNC-01", "Yeni ad", EquipmentCategory.PRESS,
                "Hol B", null, null, null, Criticality.CRITICAL, 45, null, LocalDate.now().plusDays(20)));

        assertThat(response.name()).isEqualTo("Yeni ad");
        assertThat(response.category()).isEqualTo(EquipmentCategory.PRESS);
        assertThat(response.criticality()).isEqualTo(Criticality.CRITICAL);
        assertThat(response.maintenanceIntervalDays()).isEqualTo(45);
        assertThat(response.status()).isEqualTo(EquipmentStatus.OUT_OF_ORDER);
        verify(equipmentRepository, never()).existsByCode(any());
    }

    @Test
    void updateToCodeOfAnotherEquipmentIsRefused() {  // TC-FR-3-6
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(equipment(1L, "CNC-01")));
        when(equipmentRepository.existsByCode("CNC-02")).thenReturn(true);

        assertThatThrownBy(() -> service.update(1L, request("CNC-02", null, null)))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void updateUnknownEquipmentReturnsNotFound() {  // TC-FR-3-7
        when(equipmentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99L, request("CNC-01", null, null)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void deactivateKeepsTheRecord() {  // TC-FR-4-1, TC-NFR-11-3
        Equipment existing = equipment(1L, "CNC-01");
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(workOrderRepository.findActive(1L)).thenReturn(List.of());

        EquipmentResponse response = service.deactivate(1L);

        assertThat(response.active()).isFalse();
        verify(equipmentRepository, never()).delete(any(Equipment.class));
        verify(equipmentRepository, never()).deleteById(any());
    }

    @Test
    void equipmentWithOpenWorkOrdersCannotBeDeactivated() {  // TC-FR-4-2
        Equipment existing = equipment(1L, "CNC-01");
        when(equipmentRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(workOrderRepository.findActive(1L)).thenReturn(List.of(
                new FaultWorkOrder(existing, null, "t", "d", ProductionImpact.SLOWED, false)));

        assertThatThrownBy(() -> service.deactivate(1L)).isInstanceOf(ValidationException.class);
        assertThat(existing.isActive()).isTrue();
    }

    @Test
    void searchFlagsRepeatedFailureEquipment() {  // TC-FR-31-5
        Equipment normal = equipment(1L, "CNC-01");
        Equipment critical = equipment(2L, "CNC-02");
        critical.setCriticality(Criticality.CRITICAL);
        when(equipmentRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Sort.class))).thenReturn(List.of(normal, critical));
        when(workOrderRepository.countFaultsPerEquipmentSince(any()))
                .thenReturn(List.of(new Object[] {1L, 2L}, new Object[] {2L, 2L}));

        List<EquipmentResponse> result = service.search(null, null, null, null);

        assertThat(result.get(0).repeatedFailure()).isFalse();   // normal: 2 < 3
        assertThat(result.get(1).repeatedFailure()).isTrue();    // critical: 2 >= 2
        assertThat(result.get(1).faultCount90Days()).isEqualTo(2);
    }

    @Test
    void detailOfUnknownEquipmentReturnsNotFound() {  // TC-FR-5-1
        when(equipmentRepository.findById(eq(7L))).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getDetail(7L)).isInstanceOf(NotFoundException.class);
    }
}
