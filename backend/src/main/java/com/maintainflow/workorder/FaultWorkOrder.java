package com.maintainflow.workorder;

import com.maintainflow.equipment.Equipment;
import com.maintainflow.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * A work order created from an operator's fault report (FR-7, FR-11).
 * The reporter and report time are recorded automatically.
 */
@Entity
@DiscriminatorValue("FAULT")
public class FaultWorkOrder extends WorkOrder {

    // Columns of the subclasses must be nullable because all types share one table.
    @Column(length = 120)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ProductionImpact impact;

    @Column(name = "safety_risk")
    private boolean safetyRisk;

    /** Generated UUID file name of the optional photo (FR-8, NFR-5). */
    @Column(name = "photo_file_name", length = 100)
    private String photoFileName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_id")
    private User reporter;

    protected FaultWorkOrder() {
        // for JPA
    }

    public FaultWorkOrder(Equipment equipment, User reporter, String title, String description,
                          ProductionImpact impact, boolean safetyRisk) {
        super(equipment);
        this.reporter = reporter;
        this.title = title;
        this.description = description;
        this.impact = impact;
        this.safetyRisk = safetyRisk;
    }

    @Override
    public WorkOrderType getType() {
        return WorkOrderType.FAULT;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public ProductionImpact getImpact() {
        return impact;
    }

    public boolean isSafetyRisk() {
        return safetyRisk;
    }

    public String getPhotoFileName() {
        return photoFileName;
    }

    public void setPhotoFileName(String photoFileName) {
        this.photoFileName = photoFileName;
    }

    public User getReporter() {
        return reporter;
    }
}
