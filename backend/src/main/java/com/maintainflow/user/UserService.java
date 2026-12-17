package com.maintainflow.user;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.common.exception.NotFoundException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.user.dto.CreateUserRequest;
import com.maintainflow.user.dto.TechnicianResponse;
import com.maintainflow.user.dto.UpdateUserRequest;
import com.maintainflow.user.dto.UserResponse;
import com.maintainflow.workorder.WorkOrderRepository;
import com.maintainflow.workorder.WorkOrderStatus;

/**
 * User management rules (FR-2, NFR-1, NFR-11):
 * usernames are unique, passwords are stored as BCrypt hashes, only technicians have a
 * specialty, and users are deactivated instead of deleted.
 */
@Service
@Transactional
public class UserService {

    /** Statuses that count as a technician's open workload (FR-14). */
    static final Set<WorkOrderStatus> OPEN_WORKLOAD =
            EnumSet.of(WorkOrderStatus.ASSIGNED, WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ON_HOLD);

    private final UserRepository userRepository;
    private final WorkOrderRepository workOrderRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, WorkOrderRepository workOrderRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.workOrderRepository = workOrderRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAllByOrderByFullNameAsc().stream().map(UserResponse::from).toList();
    }

    /** Loads a user or throws 404. Other modules use this to resolve user ids. */
    @Transactional(readOnly = true)
    public User getById(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("User", id));
    }

    public UserResponse create(CreateUserRequest request) {
        String username = normalizeUsername(request.username());
        if (userRepository.existsByUsername(username)) {
            throw new ValidationException("username", "Duplicate", "Username is already taken");
        }
        Specialty specialty = checkSpecialty(request.role(), request.specialty());
        User user = new User(username, passwordEncoder.encode(request.password()),
                request.fullName().trim(), request.role(), specialty);
        return UserResponse.from(userRepository.save(user));
    }

    public UserResponse update(Long id, UpdateUserRequest request, Long currentUserId) {
        User user = getById(id);
        if (id.equals(currentUserId) && request.role() != user.getRole()) {
            throw new ValidationException("role", "OwnRole", "You cannot change your own role");
        }
        if (user.getRole() == Role.TECHNICIAN && request.role() != Role.TECHNICIAN) {
            requireNoOpenWorkOrders(user);
        }
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setSpecialty(checkSpecialty(request.role(), request.specialty()));
        return UserResponse.from(user);
    }

    /**
     * Deactivated users cannot log in, but all their records remain (FR-2, NFR-11).
     */
    public UserResponse deactivate(Long id, Long currentUserId) {
        User user = getById(id);
        if (id.equals(currentUserId)) {
            throw new ValidationException("You cannot deactivate your own account");
        }
        if (user.getRole() == Role.TECHNICIAN) {
            requireNoOpenWorkOrders(user);
        }
        user.deactivate();
        return UserResponse.from(user);
    }

    /** The supervisor sets or resets a password; only the BCrypt hash is stored (NFR-1). */
    public void changePassword(Long id, String newPassword) {
        User user = getById(id);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
    }

    /** Active technicians with specialty and number of open work orders (FR-14). */
    @Transactional(readOnly = true)
    public List<TechnicianResponse> findTechnicians() {
        return userRepository.findByRoleAndActiveTrueOrderByFullNameAsc(Role.TECHNICIAN).stream()
                .map(t -> new TechnicianResponse(t.getId(), t.getFullName(), t.getSpecialty(),
                        workOrderRepository.countByAssignedTechnicianIdAndStatusIn(t.getId(), OPEN_WORKLOAD)))
                .toList();
    }

    /** Usernames are case-insensitive: "Ahmet" and "ahmet" are the same account. */
    public static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    /** Technicians must have a specialty; other roles never have one (FR-2). */
    private static Specialty checkSpecialty(Role role, Specialty specialty) {
        if (role == Role.TECHNICIAN) {
            if (specialty == null) {
                throw new ValidationException("specialty", "NotNull", "Specialty is required for technicians");
            }
            return specialty;
        }
        return null;
    }

    /** A technician who still has work cannot leave the technician pool; reassign first (FR-15). */
    private void requireNoOpenWorkOrders(User technician) {
        long open = workOrderRepository.countByAssignedTechnicianIdAndStatusIn(technician.getId(), OPEN_WORKLOAD);
        if (open > 0) {
            throw new ValidationException(null, "OpenWorkOrders",
                    "Technician has " + open + " open work orders; reassign them first");
        }
    }
}
