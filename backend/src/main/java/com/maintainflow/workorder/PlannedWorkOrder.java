package com.maintainflow.workorder;

import java.time.LocalDate;

import com.maintainflow.equipment.Equipment;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * A planned maintenance (PM) work order created by the daily scheduler (FR-23).
 * It keeps its original planned date when it is postponed (FR-27) and a link to the
 * urgent fault work order that interrupted it (FR-26).
 */
@Entity
@DiscriminatorValue("PLANNED")
public class PlannedWorkOrder extends WorkOrder {

    @Column(name = "original_planned_date")
    private LocalDate originalPlannedDate;

    @Column(name = "planned_date")
    private LocalDate plannedDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interrupted_by_id")
    private FaultWorkOrder interruptedBy;

    protected PlannedWorkOrder() {
        // for JPA
    }

    public PlannedWorkOrder(Equipment equipment, LocalDate plannedDate) {
        super(equipment);
        this.originalPlannedDate = plannedDate;
        this.plannedDate = plannedDate;
    }

    @Override
    public WorkOrderType getType() {
        return WorkOrderType.PLANNED;
    }

    public LocalDate getOriginalPlannedDate() {
        return originalPlannedDate;
    }

    public LocalDate getPlannedDate() {
        return plannedDate;
    }

    public void setPlannedDate(LocalDate plannedDate) {
        this.plannedDate = plannedDate;
    }

    public FaultWorkOrder getInterruptedBy() {
        return interruptedBy;
    }

    public void setInterruptedBy(FaultWorkOrder interruptedBy) {
        this.interruptedBy = interruptedBy;
    }
}
