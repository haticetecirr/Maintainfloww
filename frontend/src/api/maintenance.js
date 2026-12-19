import client from './client';

// Planned maintenance (FR-23 to FR-27). New planned work orders are listed with listWorkOrders
// ({ type: 'PLANNED', status: ['OPEN'] }) and assigned with assignWorkOrder (api/workOrders.js).

/** Postponed maintenance (FR-27): [{ workOrder, originalPlannedDate, plannedDate, daysLate, interruptedById, interruptedByTitle }] */
export async function listPostponed() {
  const { data } = await client.get('/work-orders/postponed');
  return data;
}

/** body: { plannedDate: 'yyyy-MM-dd', reason, version } – supervisor only (FR-27). */
export async function changePlannedDate(id, body) {
  const { data } = await client.put(`/work-orders/${id}/planned-date`, body);
  return data;
}
