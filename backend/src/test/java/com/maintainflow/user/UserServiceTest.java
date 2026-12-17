package com.maintainflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.maintainflow.common.exception.NotFoundException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.user.dto.CreateUserRequest;
import com.maintainflow.user.dto.TechnicianResponse;
import com.maintainflow.user.dto.UpdateUserRequest;
import com.maintainflow.user.dto.UserResponse;
import com.maintainflow.workorder.WorkOrderRepository;

/**
 * Unit tests of the user management rules (FR-2, NFR-1, NFR-11) without a database.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private WorkOrderRepository workOrderRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, workOrderRepository, passwordEncoder);
    }

    private static User user(long id, Role role, Specialty specialty) {
        User user = new User("user" + id, "hash", "User " + id, role, specialty);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    void createStoresBcryptHashNotPlainPassword() {  // TC-NFR-1-2
        when(userRepository.existsByUsername("ayse")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(new CreateUserRequest("ayse", "Secret123", "Ayşe Polat", Role.OPERATOR, null));

        verify(userRepository).save(org.mockito.ArgumentMatchers.argThat(saved ->
                !saved.getPasswordHash().equals("Secret123")
                        && passwordEncoder.matches("Secret123", saved.getPasswordHash())));
    }

    @Test
    void createNormalizesUsernameToLowerCase() {  // TC-FR-1-5
        when(userRepository.existsByUsername("ayse.polat")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = service.create(
                new CreateUserRequest("  Ayse.Polat ", "Secret123", "Ayşe Polat", Role.OPERATOR, null));

        assertThat(response.username()).isEqualTo("ayse.polat");
    }

    @Test
    void createRejectsDuplicateUsername() {  // TC-FR-2-12
        when(userRepository.existsByUsername("ayse")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                new CreateUserRequest("ayse", "Secret123", "Ayşe", Role.OPERATOR, null)))
                .isInstanceOf(ValidationException.class)
                .extracting("field").isEqualTo("username");
        verify(userRepository, never()).save(any());
    }

    @Test
    void technicianNeedsSpecialty() {  // TC-FR-2-13
        when(userRepository.existsByUsername("cem")).thenReturn(false);

        assertThatThrownBy(() -> service.create(
                new CreateUserRequest("cem", "Secret123", "Cem", Role.TECHNICIAN, null)))
                .isInstanceOf(ValidationException.class)
                .extracting("field").isEqualTo("specialty");
    }

    @Test
    void specialtyIsDroppedForNonTechnicians() {  // TC-FR-2-14
        when(userRepository.existsByUsername("op")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = service.create(
                new CreateUserRequest("op", "Secret123", "Op", Role.OPERATOR, Specialty.MECHANICAL));

        assertThat(response.specialty()).isNull();
    }

    @Test
    void updateChangesNameRoleAndSpecialty() {  // TC-FR-2-15
        User operator = user(5, Role.OPERATOR, null);
        when(userRepository.findById(5L)).thenReturn(Optional.of(operator));

        UserResponse response = service.update(5L,
                new UpdateUserRequest("Yeni Ad", Role.TECHNICIAN, Specialty.ELECTRICAL), 1L);

        assertThat(response.fullName()).isEqualTo("Yeni Ad");
        assertThat(response.role()).isEqualTo(Role.TECHNICIAN);
        assertThat(response.specialty()).isEqualTo(Specialty.ELECTRICAL);
    }

    @Test
    void updateOfUnknownUserThrowsNotFound() {  // TC-FR-2-16
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(99L, new UpdateUserRequest("X", Role.OPERATOR, null), 1L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void supervisorCannotChangeOwnRole() {  // TC-FR-2-17
        User supervisor = user(1, Role.SUPERVISOR, null);
        when(userRepository.findById(1L)).thenReturn(Optional.of(supervisor));

        assertThatThrownBy(() -> service.update(1L, new UpdateUserRequest("Me", Role.OPERATOR, null), 1L))
                .isInstanceOf(ValidationException.class);
        assertThat(supervisor.getRole()).isEqualTo(Role.SUPERVISOR);
    }

    @Test
    void technicianWithOpenWorkCannotChangeRole() {  // TC-FR-2-18
        User technician = user(3, Role.TECHNICIAN, Specialty.MECHANICAL);
        when(userRepository.findById(3L)).thenReturn(Optional.of(technician));
        when(workOrderRepository.countByAssignedTechnicianIdAndStatusIn(eq(3L), anyCollection())).thenReturn(2L);

        assertThatThrownBy(() -> service.update(3L, new UpdateUserRequest("T", Role.OPERATOR, null), 1L))
                .isInstanceOf(ValidationException.class);
        assertThat(technician.getRole()).isEqualTo(Role.TECHNICIAN);
    }

    @Test
    void deactivateKeepsUserButMarksInactive() {  // TC-FR-2-19
        User operator = user(5, Role.OPERATOR, null);
        when(userRepository.findById(5L)).thenReturn(Optional.of(operator));

        UserResponse response = service.deactivate(5L, 1L);

        assertThat(response.active()).isFalse();
        assertThat(operator.isActive()).isFalse();
        verify(userRepository, never()).delete(any());
    }

    @Test
    void cannotDeactivateOwnAccount() {  // TC-FR-2-20
        when(userRepository.findById(1L)).thenReturn(Optional.of(user(1, Role.SUPERVISOR, null)));

        assertThatThrownBy(() -> service.deactivate(1L, 1L)).isInstanceOf(ValidationException.class);
    }

    @Test
    void cannotDeactivateTechnicianWithOpenWork() {  // TC-FR-2-21
        User technician = user(3, Role.TECHNICIAN, Specialty.MECHANICAL);
        when(userRepository.findById(3L)).thenReturn(Optional.of(technician));
        when(workOrderRepository.countByAssignedTechnicianIdAndStatusIn(eq(3L), anyCollection())).thenReturn(1L);

        assertThatThrownBy(() -> service.deactivate(3L, 1L)).isInstanceOf(ValidationException.class);
        assertThat(technician.isActive()).isTrue();
    }

    @Test
    void changePasswordStoresNewHash() {  // TC-FR-2-22
        User operator = user(5, Role.OPERATOR, null);
        when(userRepository.findById(5L)).thenReturn(Optional.of(operator));

        service.changePassword(5L, "NewPassword1");

        assertThat(passwordEncoder.matches("NewPassword1", operator.getPasswordHash())).isTrue();
    }

    @Test
    void techniciansIncludeOpenWorkOrderCount() {  // TC-FR-14-2
        User technician = user(3, Role.TECHNICIAN, Specialty.ELECTRICAL);
        when(userRepository.findByRoleAndActiveTrueOrderByFullNameAsc(Role.TECHNICIAN)).thenReturn(List.of(technician));
        when(workOrderRepository.countByAssignedTechnicianIdAndStatusIn(3L, UserService.OPEN_WORKLOAD)).thenReturn(4L);

        List<TechnicianResponse> result = service.findTechnicians();

        assertThat(result).containsExactly(new TechnicianResponse(3L, "User 3", Specialty.ELECTRICAL, 4L));
    }
}
