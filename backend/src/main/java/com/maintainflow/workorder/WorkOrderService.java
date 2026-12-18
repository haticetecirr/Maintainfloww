package com.maintainflow.workorder;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.maintainflow.common.exception.ConcurrentModificationException;
import com.maintainflow.common.exception.ForbiddenException;
import com.maintainflow.common.exception.InvalidTransitionException;
import com.maintainflow.common.exception.NotFoundException;
import com.maintainflow.common.exception.PmConflictException;
import com.maintainflow.common.exception.ValidationException;
import com.maintainflow.equipment.Equipment;
import com.maintainflow.equipment.EquipmentService;
import com.maintainflow.file.PhotoStorageService;
import com.maintainflow.security.CurrentUser;
import com.maintainflow.user.Role;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;
import com.maintainflow.workorder.dto.AssignRequest;
import com.maintainflow.workorder.dto.CommentResponse;
import com.maintainflow.workorder.dto.FaultReportRequest;
import com.maintainflow.workorder.dto.PartRequest;
import com.maintainflow.workorder.dto.PmConflictDetails;
import com.maintainflow.workorder.dto.PriorityChangeRequest;
import com.maintainflow.workorder.dto.RejectRequest;
import com.maintainflow.workorder.dto.StatusChangeRequest;
import com.maintainflow.workorder.dto.WorkOrderDetailResponse;
import com.maintainflow.workorder.dto.WorkOrderSummary;
import com.maintainflow.workorder.dto.WorkRecordRequest;
import com.maintainflow.workorder.dto.WorkRecordResponse;
import com.maintainflow.workorder.event.WorkOrderEvent;
import com.maintainflow.workorder.event.WorkOrderEventType;
import com.maintainflow.workorder.factory.FaultReportCommand;
import com.maintainflow.workorder.factory.WorkOrderFactory;
import com.maintainflow.workorder.priority.PriorityStrategy;
import com.maintainflow.workorder.state.TransitionContext;
import com.maintainflow.workorder.state.WorkOrderState;
import com.maintainflow.workorder.state.WorkOrderStateRegistry;

/**
 * Module 3: fault reporting, review, priority and assignment (UC-5 to UC-8, FR-7 to FR-16, FR-26).
 * Module 4: work order lifecycle and work record (UC-9, UC-10, FR-17 to FR-21).
 * <p>
 * Status rules live in the state classes (State), the priority rules in {@link PriorityStrategy}
 * (Strategy) and creation in {@link WorkOrderFactory} (Factory). After every change the service
 * publishes a {@link WorkOrderEvent} (Observer); the audit, notification and equipment status
 * listeners react to it. Role checks are on the controller; ownership checks are here.
 */
@Service
@Transactional
public class WorkOrderService {

    /** Order of the lists: most urgent first, then the earliest target date, then the oldest. */
    private static final Comparator<WorkOrder> BY_PRIORITY = Comparator
            .comparing(WorkOrder::getPriority)
            .thenComparing(WorkOrder::getTargetDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(WorkOrder::getCreatedAt);

    private static final Comparator<WorkOrder> NEWEST_FIRST = Comparator
            .comparing(WorkOrder::getCreatedAt).reversed();

    private final WorkOrderRepository workOrderRepository;
    private final UserRepository userRepository;
    private final EquipmentService equipmentService;
    private final WorkOrderFactory factory;
    private final PriorityStrategy priorityStrategy;
    private final WorkOrderStateRegistry states;
    private final PhotoStorageService photoStorage;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher events;

    public WorkOrderService(WorkOrderRepository workOrderRepository, UserRepository userRepository,
                            EquipmentService equipmentService, WorkOrderFactory factory,
                            PriorityStrategy priorityStrategy, WorkOrderStateRegistry states,
                            PhotoStorageService photoStorage, CurrentUser currentUser,
                            ApplicationEventPublisher events) {
        this.workOrderRepository = workOrderRepository;
        this.userRepository = userRepository;
        this.equipmentService = equipmentService;
        this.factory = factory;
        this.priorityStrategy = priorityStrategy;
        this.states = states;
        this.photoStorage = photoStorage;
        this.currentUser = currentUser;
        this.events = events;
    }

    // ---------------------------------------------------------------- reporting (UC-5)

    /**
     * FR-7, FR-8, FR-11: creates a fault work order (status Open, suggested priority and target
     * date) for an active equipment. Reporter and time are set automatically; the photo is optional.
     */
    public WorkOrderSummary reportFault(FaultReportRequest request, MultipartFile photo) {
        Equipment equipment = equipmentService.getById(request.equipmentId());
        if (!equipment.isActive()) {
            throw new ValidationException("equipmentId", "InactiveEquipment",
                    "Inactive equipment cannot get new fault reports");
        }
        User reporter = currentUser.get();
        FaultWorkOrder wo = factory.createFaultWorkOrder(new FaultReportCommand(request.title(),
                request.description(), request.impact(), request.hasSafetyRisk()), equipment, reporter);
        if (photo != null && !photo.isEmpty()) {
            wo.setPhotoFileName(photoStorage.store(photo));
        }
        workOrderRepository.save(wo);
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.CREATED, wo, reporter, null, wo.getStatus(), null));
        return WorkOrderSummary.from(wo, LocalDateTime.now());
    }

    // ---------------------------------------------------------------- lists and detail (FR-9, FR-10)

    /**
     * Work order list with optional filters. {@code mine} means "my reports" for an operator
     * (FR-10) and "assigned to me" for a technician (FR-19); a supervisor gets everything.
     */
    @Transactional(readOnly = true)
    public List<WorkOrderSummary> list(Long equipmentId, WorkOrderType type, List<WorkOrderStatus> statuses,
                                       Boolean active, boolean mine) {
        Specification<WorkOrder> spec = Specification.allOf(
                WorkOrderSpecifications.hasEquipment(equipmentId),
                WorkOrderSpecifications.hasType(type),
                WorkOrderSpecifications.hasStatusIn(statuses),
                WorkOrderSpecifications.isActive(active));
        Comparator<WorkOrder> order = BY_PRIORITY;
        if (mine) {
            if (currentUser.hasRole(Role.OPERATOR)) {
                spec = spec.and(WorkOrderSpecifications.reportedBy(currentUser.id()));
                order = NEWEST_FIRST;
            } else if (currentUser.hasRole(Role.TECHNICIAN)) {
                spec = spec.and(WorkOrderSpecifications.assignedTo(currentUser.id()));
            }
        }
        LocalDateTime now = LocalDateTime.now();
        return workOrderRepository.findAll(spec).stream()
                .sorted(order)
                .map(w -> WorkOrderSummary.from(w, now))
                .toList();
    }

    /** Detail with the full report, comments and the last 4 work orders on the machine (FR-10, FR-19). */
    @Transactional(readOnly = true)
    public WorkOrderDetailResponse getDetail(Long id) {
        WorkOrder wo = getById(id);
        LocalDateTime now = LocalDateTime.now();
        List<WorkOrderSummary> recent = workOrderRepository
                .findTop5ByEquipmentIdOrderByCreatedAtDescIdDesc(wo.getEquipment().getId()).stream()
                .filter(w -> !w.getId().equals(wo.getId()))
                .limit(4)
                .map(w -> WorkOrderSummary.from(w, now))
                .toList();
        List<CommentResponse> comments = wo.getComments().stream().map(CommentResponse::from).toList();
        String description = null;
        boolean hasPhoto = false;
        Priority suggested = null;
        if (wo instanceof FaultWorkOrder fault) {
            description = fault.getDescription();
            hasPhoto = fault.getPhotoFileName() != null;
            suggested = priorityStrategy.suggest(fault.getImpact(), fault.isSafetyRisk(),
                    wo.getEquipment().getCriticality());
        }
        return new WorkOrderDetailResponse(WorkOrderSummary.from(wo, now), description, hasPhoto, suggested,
                comments, recent, WorkRecordResponse.from(wo));
    }

    /** The photo of a fault report (FR-8). */
    @Transactional(readOnly = true)
    public Resource getPhoto(Long id) {
        if (getById(id) instanceof FaultWorkOrder fault && fault.getPhotoFileName() != null) {
            return photoStorage.load(fault.getPhotoFileName());
        }
        throw new NotFoundException("Photo of work order", id);
    }

    /**
     * FR-10: the reporting operator comments on their own report until it is Closed or Rejected;
     * a supervisor may comment on any fault report. Technicians cannot comment (SRS Section 4).
     */
    public CommentResponse addComment(Long id, String text) {
        WorkOrder wo = getById(id);
        if (!(wo instanceof FaultWorkOrder fault)) {
            throw new ValidationException("Comments can be added only to fault reports");
        }
        User author = currentUser.get();
        if (author.getRole() == Role.TECHNICIAN) {
            throw new ForbiddenException("Technicians cannot comment on fault reports");
        }
        if (author.getRole() == Role.OPERATOR
                && (fault.getReporter() == null || !Objects.equals(fault.getReporter().getId(), author.getId()))) {
            throw new ForbiddenException("Operators can comment only on their own reports");
        }
        if (wo.getStatus().isFinal()) {
            throw new InvalidTransitionException("Comments are not possible on a closed or rejected report");
        }
        Comment comment = new Comment(author, text.trim());
        wo.addComment(comment);
        workOrderRepository.flush();
        return CommentResponse.from(comment);
    }

    // ---------------------------------------------------------------- review and assignment (UC-7, UC-8)

    /**
     * FR-14, FR-15, FR-26: assigns a technician (Open → Assigned) or reassigns with a reason.
     * An Urgent fault for a technician who has planned maintenance In Progress needs the
     * supervisor's confirmation first (409 PM_CONFLICT); after confirmation the planned work order
     * is put On Hold and linked to the urgent one, in the same transaction.
     */
    public WorkOrderSummary assign(Long id, AssignRequest request) {
        WorkOrder wo = getForUpdate(id, request.version());
        User actor = currentUser.get();
        User technician = loadActiveTechnician(request.technicianId());
        User previous = wo.getAssignedTechnician();

        List<PlannedWorkOrder> runningPm = wo instanceof FaultWorkOrder && wo.getPriority() == Priority.URGENT
                ? workOrderRepository.findPlannedInProgressOf(technician.getId())
                : List.of();
        if (!runningPm.isEmpty() && !request.confirmPausePm()) {
            PlannedWorkOrder pm = runningPm.get(0);
            throw new PmConflictException("Technician has planned maintenance in progress",
                    new PmConflictDetails(pm.getId(), pm.getEquipment().getCode(), pm.getEquipment().getName(),
                            pm.getPlannedDate()));
        }

        states.stateOf(wo.getStatus()).assign(new TransitionContext(wo, actor, request.reason(), technician));
        boolean reassigned = previous != null;
        events.publishEvent(new WorkOrderEvent(
                reassigned ? WorkOrderEventType.REASSIGNED : WorkOrderEventType.ASSIGNED,
                wo, actor, previous, technician, reassigned ? request.reason().trim() : null));

        for (PlannedWorkOrder pm : runningPm) {
            pausePlannedWorkOrder(pm, (FaultWorkOrder) wo, actor);
        }
        return WorkOrderSummary.from(wo, LocalDateTime.now());
    }

    /**
     * FR-12, FR-13, FR-15: the supervisor accepts or changes the suggested priority. The target
     * date is recalculated from the creation time. Once a technician is assigned, a reason is needed.
     */
    public WorkOrderSummary changePriority(Long id, PriorityChangeRequest request) {
        WorkOrder wo = getForUpdate(id, request.version());
        if (wo.getStatus().isFinal()) {
            throw new InvalidTransitionException("Priority of a closed or rejected work order cannot change");
        }
        if (wo.getPriority() == request.priority()) {
            throw new ValidationException("priority", "SamePriority", "The work order already has this priority");
        }
        String reason = request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();
        if (wo.getStatus() != WorkOrderStatus.OPEN && reason == null) {
            throw new ValidationException("reason", "NotBlank", "A reason is required");
        }
        Priority old = wo.getPriority();
        wo.setPriority(request.priority());
        wo.setTargetDate(priorityStrategy.targetDate(request.priority(), wo.getCreatedAt()));
        // Target date moved: a new "target date passed" notification may be sent later.
        wo.setOverdueNotified(false);
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.PRIORITY_CHANGED, wo, currentUser.get(),
                old, request.priority(), reason));
        return WorkOrderSummary.from(wo, LocalDateTime.now());
    }

    /** FR-16: rejects a wrong or duplicate report with a reason. It is never deleted (NFR-11). */
    public WorkOrderSummary reject(Long id, RejectRequest request) {
        WorkOrder wo = getForUpdate(id, request.version());
        User actor = currentUser.get();
        WorkOrderStatus old = wo.getStatus();
        states.stateOf(old).reject(TransitionContext.of(wo, actor, request.reason()));
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, wo, actor, old,
                wo.getStatus(), request.reason().trim()));
        return WorkOrderSummary.from(wo, LocalDateTime.now());
    }

    // ---------------------------------------------------------------- lifecycle (UC-9, UC-10)

    /**
     * The lifecycle actions of FR-17. Each one is carried out by the state class of the current
     * status (State pattern); the service never checks the status itself. Who may do it and which
     * reason is needed are checked in the state classes too.
     */
    public enum LifecycleAction {
        START(WorkOrderState::start),
        HOLD(WorkOrderState::hold),
        RESUME(WorkOrderState::resume),
        COMPLETE(WorkOrderState::complete),
        CLOSE(WorkOrderState::close),
        SEND_BACK(WorkOrderState::sendBack),
        REOPEN(WorkOrderState::reopen);

        private final BiConsumer<WorkOrderState, TransitionContext> transition;

        LifecycleAction(BiConsumer<WorkOrderState, TransitionContext> transition) {
            this.transition = transition;
        }
    }

    /**
     * FR-17, FR-18, FR-21: changes the status with one lifecycle action and publishes the event
     * (Observer): {@code REOPENED} for a reopen, {@code STATUS_CHANGED} for all others. The audit
     * log, notifications and equipment status react to it in the same transaction.
     * A reopened work order gets a new target date from its priority, counted from now (FR-13).
     */
    public WorkOrderSummary changeStatus(Long id, LifecycleAction action, StatusChangeRequest request) {
        WorkOrder wo = getForUpdate(id, request.version());
        User actor = currentUser.get();
        WorkOrderStatus old = wo.getStatus();
        String reason = request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();

        action.transition.accept(states.stateOf(old), TransitionContext.of(wo, actor, reason));

        if (action == LifecycleAction.REOPEN) {
            wo.setTargetDate(priorityStrategy.targetDate(wo.getPriority(), LocalDateTime.now()));
            wo.setOverdueNotified(false);
        }
        WorkOrderEventType type = action == LifecycleAction.REOPEN
                ? WorkOrderEventType.REOPENED : WorkOrderEventType.STATUS_CHANGED;
        events.publishEvent(new WorkOrderEvent(type, wo, actor, old, wo.getStatus(), reason));
        workOrderRepository.flush();
        return WorkOrderSummary.from(wo, LocalDateTime.now());
    }

    /**
     * FR-20: the assigned technician saves findings, actions taken, parts and the completion note.
     * Notes can be saved at any time before completion (Assigned, In Progress or On Hold).
     * Saving is not a status change, so no event is published.
     */
    public WorkOrderDetailResponse saveWorkRecord(Long id, WorkRecordRequest request) {
        WorkOrder wo = getForUpdate(id, request.version());
        User actor = currentUser.get();
        User assigned = wo.getAssignedTechnician();
        if (assigned == null || !Objects.equals(assigned.getId(), actor.getId())) {
            throw new ForbiddenException("Only the assigned technician can record the work");
        }
        if (wo.getStatus() != WorkOrderStatus.ASSIGNED && wo.getStatus() != WorkOrderStatus.IN_PROGRESS
                && wo.getStatus() != WorkOrderStatus.ON_HOLD) {
            throw new InvalidTransitionException("The work record can be changed only before completion");
        }
        wo.updateWorkRecord(request.findings(), request.actionsTaken(), request.completionNote(),
                request.noPartsUsed(), request.partsOrEmpty().stream().map(PartRequest::toPartUsage).toList());
        workOrderRepository.flush();
        return getDetail(id);
    }

    // ---------------------------------------------------------------- helpers

    public WorkOrder getById(Long id) {
        return workOrderRepository.findById(id).orElseThrow(() -> new NotFoundException("Work order", id));
    }

    /** Loads the work order and refuses a stale version (NFR-12). */
    private WorkOrder getForUpdate(Long id, Long version) {
        WorkOrder wo = getById(id);
        if (version == null || version != wo.getVersion()) {
            throw new ConcurrentModificationException();
        }
        return wo;
    }

    private User loadActiveTechnician(Long technicianId) {
        User user = userRepository.findById(technicianId)
                .orElseThrow(() -> new NotFoundException("User", technicianId));
        if (user.getRole() != Role.TECHNICIAN || !user.isActive()) {
            throw new ValidationException("technicianId", "NotTechnician",
                    "Only an active technician can be assigned");
        }
        return user;
    }

    /** FR-26: the planned work order goes On Hold through the State pattern; all notes are kept. */
    private void pausePlannedWorkOrder(PlannedWorkOrder pm, FaultWorkOrder urgent, User actor) {
        String reason = "Interrupted by urgent work order #" + urgent.getId();
        WorkOrderStatus old = pm.getStatus();
        states.stateOf(old).hold(TransitionContext.of(pm, actor, reason));
        pm.setInterruptedBy(urgent);
        events.publishEvent(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, pm, actor, old,
                pm.getStatus(), reason));
    }
}
