import client from './client';

// Equipment register endpoints (FR-3 to FR-6, FR-31).
// Everyone can read; create, update and deactivate are supervisor only.

/** filters: { q, category, status, active } – empty values are not sent. */
export async function listEquipment(filters = {}) {
  const params = Object.fromEntries(
    Object.entries(filters).filter(([, v]) => v !== '' && v !== null && v !== undefined),
  );
  const { data } = await client.get('/equipment', { params });
  return data;
}

/** Detail page: { equipment, openWorkOrders, history } (FR-5). */
export async function getEquipmentDetail(id) {
  const { data } = await client.get(`/equipment/${id}`);
  return data;
}

export async function createEquipment(equipment) {
  const { data } = await client.post('/equipment', equipment);
  return data;
}

export async function updateEquipment(id, equipment) {
  const { data } = await client.put(`/equipment/${id}`, equipment);
  return data;
}

export async function deactivateEquipment(id) {
  const { data } = await client.patch(`/equipment/${id}/deactivate`);
  return data;
}

/** Equipment flagged as repeated-failure (FR-31), for the dashboard. */
export async function listRepeatedFailures() {
  const { data } = await client.get('/equipment/repeated-failures');
  return data;
}
