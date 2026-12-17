import client from './client';

// User management endpoints (FR-2, FR-14). Supervisor only.

export async function listUsers() {
  const { data } = await client.get('/users');
  return data;
}

export async function createUser(user) {
  const { data } = await client.post('/users', user);
  return data;
}

export async function updateUser(id, user) {
  const { data } = await client.put(`/users/${id}`, user);
  return data;
}

export async function deactivateUser(id) {
  const { data } = await client.patch(`/users/${id}/deactivate`);
  return data;
}

export async function changePassword(id, newPassword) {
  await client.put(`/users/${id}/password`, { newPassword });
}

export async function listTechnicians() {
  const { data } = await client.get('/users/technicians');
  return data;
}
