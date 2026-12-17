// Keeps the JWT and the logged-in user in localStorage so a page reload keeps the session.
// The token expires after 8 hours (NFR-2); an expired session is cleared automatically.

const KEY = 'maintainflow.session';

export function saveSession({ token, expiresAt, user }) {
  localStorage.setItem(KEY, JSON.stringify({ token, expiresAt, user }));
}

export function loadSession() {
  try {
    const session = JSON.parse(localStorage.getItem(KEY));
    if (!session?.token) return null;
    if (session.expiresAt && new Date(session.expiresAt) <= new Date()) {
      clearSession();
      return null;
    }
    return session;
  } catch {
    return null;
  }
}

export function getToken() {
  return loadSession()?.token ?? null;
}

export function clearSession() {
  localStorage.removeItem(KEY);
}
