import client from './client';

/**
 * Shared dashboard (FR-30, FR-31): { openWorkOrders, overdueWorkOrders, outOfOrderEquipment,
 * repeatedFailures, plannedDueNext7Days, overduePlanned, reopened, onHold, technicianWorkload, generatedAt }
 */
export async function getDashboard() {
  const { data } = await client.get('/dashboard');
  return data;
}
