package com.maintainflow.equipment.dto;

import java.util.List;

/**
 * Equipment detail page (FR-5): the equipment with its current status, its open work orders
 * (not Closed or Rejected) and its history of finished (Closed or Rejected) work orders, newest first.
 */
public record EquipmentDetailResponse(EquipmentResponse equipment, List<WorkOrderHistoryItem> openWorkOrders,
                                      List<WorkOrderHistoryItem> history) {
}
