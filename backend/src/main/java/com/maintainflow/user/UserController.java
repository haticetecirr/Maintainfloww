package com.maintainflow.user;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.maintainflow.security.CurrentUser;
import com.maintainflow.user.dto.ChangePasswordRequest;
import com.maintainflow.user.dto.CreateUserRequest;
import com.maintainflow.user.dto.TechnicianResponse;
import com.maintainflow.user.dto.UpdateUserRequest;
import com.maintainflow.user.dto.UserResponse;

import jakarta.validation.Valid;

/**
 * User management endpoints (UC-2, FR-2). Only supervisors may use them (SRS Section 4).
 * There is deliberately no DELETE endpoint (NFR-11).
 */
@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('SUPERVISOR')")
public class UserController {

    private final UserService userService;
    private final CurrentUser currentUser;

    public UserController(UserService userService, CurrentUser currentUser) {
        this.userService = userService;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<UserResponse> list() {
        return userService.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return userService.create(request);
    }

    @PutMapping("/{uid}")
    public UserResponse update(@PathVariable Long uid, @Valid @RequestBody UpdateUserRequest request) {
        return userService.update(uid, request, currentUser.id());
    }

    @PatchMapping("/{uid}/deactivate")
    public UserResponse deactivate(@PathVariable Long uid) {
        return userService.deactivate(uid, currentUser.id());
    }

    @PutMapping("/{uid}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@PathVariable Long uid, @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(uid, request.newPassword());
    }

    /** Technicians with specialty and open work order count for the assignment screen (FR-14). */
    @GetMapping("/technicians")
    public List<TechnicianResponse> technicians() {
        return userService.findTechnicians();
    }
}
