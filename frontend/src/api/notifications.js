import client from './client';

// In-app notifications of the logged-in user (FR-29). Every user sees only their own.

/** The newest 50: [{ id, type, urgent, read, createdAt, workOrderId, workOrderType, title, priority, equipmentCode, equipmentName }] */
export async function listNotifications() {
  const { data } = await client.get('/notifications');
  return data;
}

/** Number of unread notifications; the menu polls it every 30 seconds (SDD Section 2.4). */
export async function getUnreadCount() {
  const { data } = await client.get('/notifications/unread-count');
  return data.count;
}

export async function markNotificationRead(id) {
  const { data } = await client.post(`/notifications/${id}/read`);
  return data;
}

export async function markAllNotificationsRead() {
  const { data } = await client.post('/notifications/read-all');
  return data;
}
