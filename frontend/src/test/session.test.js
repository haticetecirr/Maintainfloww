import { describe, expect, it } from 'vitest';
import { clearSession, getToken, loadSession, saveSession } from '../auth/session';

describe('session storage', () => {
  it('keeps a valid session', () => {
    saveSession({ token: 'abc', expiresAt: new Date(Date.now() + 60_000).toISOString(), user: { id: 1 } });
    expect(getToken()).toBe('abc');
    expect(loadSession().user.id).toBe(1);
  });

  it('drops an expired session (8-hour token, NFR-2)', () => {
    saveSession({ token: 'abc', expiresAt: new Date(Date.now() - 1000).toISOString(), user: { id: 1 } });
    expect(loadSession()).toBeNull();
    expect(getToken()).toBeNull();
  });

  it('clears the session on logout', () => {
    saveSession({ token: 'abc', expiresAt: null, user: { id: 1 } });
    clearSession();
    expect(getToken()).toBeNull();
  });
});
