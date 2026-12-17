import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from '../api/auth';
import { tr } from '../i18n/tr';
import { apiError, renderApp, supervisor } from './utils';

vi.mock('../api/auth');

describe('LoginPage (UC-1, FR-1)', () => {
  beforeEach(() => vi.resetAllMocks());

  it('logs in and opens the home page with the user name', async () => {
    authApi.login.mockResolvedValue({ token: 't', expiresAt: new Date(Date.now() + 3600_000).toISOString(), user: supervisor });
    renderApp('/login');

    await userEvent.type(screen.getByLabelText(tr.login.username), 'supervisor1');
    await userEvent.type(screen.getByLabelText(tr.login.password), 'Demo1234');
    await userEvent.click(screen.getByRole('button', { name: tr.login.submit }));

    expect(authApi.login).toHaveBeenCalledWith('supervisor1', 'Demo1234');
    expect(await screen.findByText(`${tr.home.welcome}, ${supervisor.fullName}`)).toBeInTheDocument();
  });

  it('shows a Turkish error for wrong credentials', async () => {
    authApi.login.mockRejectedValue(apiError(401, 'UNAUTHORIZED'));
    renderApp('/login');

    await userEvent.type(screen.getByLabelText(tr.login.username), 'x');
    await userEvent.type(screen.getByLabelText(tr.login.password), 'wrong');
    await userEvent.click(screen.getByRole('button', { name: tr.login.submit }));

    expect(await screen.findByRole('alert')).toHaveTextContent(tr.login.invalidCredentials);
  });

  it('disables the button while fields are empty', () => {
    renderApp('/login');
    expect(screen.getByRole('button', { name: tr.login.submit })).toBeDisabled();
  });

  it('sends anonymous users to the login page', async () => {
    renderApp('/users');
    await waitFor(() => expect(screen.getByRole('heading', { name: tr.login.title })).toBeInTheDocument());
  });
});
