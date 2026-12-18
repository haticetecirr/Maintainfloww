package com.maintainflow.workorder.dto;

import java.util.List;

import com.maintainflow.workorder.Priority;

/**
 * Work order detail: the summary plus the full report, the comments, the technician's work record
 * and the last 4 work orders on the same equipment (FR-10, FR-19, FR-20).
 *
 * @param suggestedPriority the system's suggestion for a fault report (FR-12), shown next to the
 *                          current priority so the supervisor sees whether it was changed
 * @param hasPhoto          true when a photo can be loaded from {@code GET /api/work-orders/{id}/photo}
 * @param workRecord        findings, actions, parts and completion note (module 4, FR-20)
 */
public record WorkOrderDetailResponse(WorkOrderSummary workOrder, String description, boolean hasPhoto,
                                      Priority suggestedPriority, List<CommentResponse> comments,
                                      List<WorkOrderSummary> recentOnEquipment, WorkRecordResponse workRecord) {
}
