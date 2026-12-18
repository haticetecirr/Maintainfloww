import client from './client';

// Work order endpoints. Module 3: fault reporting, lists, review and assignment
// (FR-7 to FR-16, FR-26). Changes send the version the user saw (NFR-12).

/** report: { equipmentId, title, description, impact, safetyRisk }, photo: File | null (FR-7, FR-8). */
export async function reportFault(report, photo) {
  const form = new FormData();
  Object.entries(report).forEach(([key, value]) => form.append(key, String(value)));
  if (photo) form.append('photo', photo);
  const { data } = await client.post('/work-orders/faults', form);
  return data;
}

/**
 * filters: { equipmentId, type, status (array), active, mine } – empty values are not sent.
 * Several statuses are sent comma separated: status=OPEN,ASSIGNED.
 */
export async function listWorkOrders(filters = {}) {
  const params = {};
  Object.entries(filters).forEach(([key, value]) => {
    if (value === '' || value === null || value === undefined) return;
    if (Array.isArray(value)) {
      if (value.length > 0) params[key] = value.join(',');
    } else {
      params[key] = value;
    }
  });
  const { data } = await client.get('/work-orders', { params });
  return data;
}

/** { workOrder, description, hasPhoto, suggestedPriority, comments, recentOnEquipment } */
export async function getWorkOrder(id) {
  const { data } = await client.get(`/work-orders/${id}`);
  return data;
}

/** The photo needs the JWT, so it is loaded as a blob and shown with an object URL. */
export async function getWorkOrderPhoto(id) {
  const { data } = await client.get(`/work-orders/${id}/photo`, { responseType: 'blob' });
  return data;
}

export async function addComment(id, text) {
  const { data } = await client.post(`/work-orders/${id}/comments`, { text });
  return data;
}

/** body: { technicianId, reason, version, confirmPausePm } (FR-14, FR-15, FR-26) */
export async function assignWorkOrder(id, body) {
  const { data } = await client.post(`/work-orders/${id}/assign`, body);
  return data;
}

/** body: { priority, reason, version } (FR-12, FR-15) */
export async function changePriority(id, body) {
  const { data } = await client.put(`/work-orders/${id}/priority`, body);
  return data;
}

/** body: { reason, version } (FR-16) */
export async function rejectWorkOrder(id, body) {
  const { data } = await client.post(`/work-orders/${id}/reject`, body);
  return data;
}

// Module 4: work order lifecycle, work record and audit history (FR-17 to FR-21, FR-32).

/** Lifecycle action paths of the API (SDD Section 2.6). */
export const LIFECYCLE_PATHS = {
  start: 'start',
  hold: 'hold',
  resume: 'resume',
  complete: 'complete',
  close: 'close',
  sendBack: 'send-back',
  reopen: 'reopen',
};

/** action: a key of LIFECYCLE_PATHS; body: { reason, version } (reason only for hold, sendBack, reopen). */
export async function changeStatus(id, action, body) {
  const { data } = await client.post(`/work-orders/${id}/${LIFECYCLE_PATHS[action]}`, body);
  return data;
}

/**
 * record: { findings, actionsTaken, completionNote, noPartsUsed, parts: [{ name, code, quantity, unit }], version }
 * Returns the updated work order detail (FR-20).
 */
export async function saveWorkRecord(id, record) {
  const { data } = await client.put(`/work-orders/${id}/work-record`, record);
  return data;
}

/** [{ id, action, timestamp, userName, userRole, oldValue, newValue, reason }], oldest first (FR-32). */
export async function getHistory(id) {
  const { data } = await client.get(`/work-orders/${id}/history`);
  return data;
}
