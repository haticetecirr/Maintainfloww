import { render } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../auth/AuthContext';
import { AppRoutes } from '../App';
import { saveSession } from '../auth/session';

/** Logs the given user in (as if after login) and renders the app at the given path. */
export function renderApp(path, user) {
  if (user) {
    saveSession({ token: 'test-token', expiresAt: new Date(Date.now() + 3600_000).toISOString(), user });
  }
  return render(
    <AuthProvider>
      <MemoryRouter initialEntries={[path]}>
        <AppRoutes />
      </MemoryRouter>
    </AuthProvider>,
  );
}

export const supervisor = { id: 1, username: 'supervisor1', fullName: 'Serkan Uçar', role: 'SUPERVISOR', specialty: null, active: true };
export const operator = { id: 9, username: 'operator1', fullName: 'Ahmet Yılmaz', role: 'OPERATOR', specialty: null, active: true };
export const technician = { id: 3, username: 'tech1', fullName: 'Cem Yavuz', role: 'TECHNICIAN', specialty: 'MECHANICAL', active: true };

/** Builds an Axios-like error with an API error body. */
export function apiError(status, code, fieldErrors = []) {
  const error = new Error('Request failed');
  error.response = { status, data: { status, code, message: code, fieldErrors } };
  return error;
}
