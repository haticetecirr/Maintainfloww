import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as usersApi from '../api/users';
import { tr } from '../i18n/tr';
import { apiError, operator, renderApp, supervisor, technician } from './utils';

vi.mock('../api/users');

describe('UsersPage (UC-2, FR-2)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    usersApi.listUsers.mockResolvedValue([supervisor, operator, technician]);
  });

  it('lists users with Turkish role and specialty names', async () => {
    renderApp('/users', supervisor);

    expect(await screen.findByText(operator.fullName)).toBeInTheDocument();
    const row = screen.getByText(technician.fullName).closest('tr');
    expect(within(row).getByText(tr.roles.TECHNICIAN)).toBeInTheDocument();
    expect(within(row).getByText(tr.specialties.MECHANICAL)).toBeInTheDocument();
    expect(within(row).getByText(tr.users.active)).toBeInTheDocument();
  });

  it('filters by name', async () => {
    renderApp('/users', supervisor);
    await screen.findByText(operator.fullName);

    await userEvent.type(screen.getByLabelText(tr.users.search), 'cem');

    expect(screen.getByText(technician.fullName)).toBeInTheDocument();
    expect(screen.queryByText(operator.fullName)).not.toBeInTheDocument();
  });

  it('does not offer deactivation of the own account', async () => {
    renderApp('/users', supervisor);
    const row = (await screen.findByText(supervisor.username)).closest('tr');
    expect(within(row).queryByRole('button', { name: tr.users.deactivate })).not.toBeInTheDocument();
  });

  it('creates a technician and shows it in the list', async () => {
    const created = { id: 20, username: 'newtech', fullName: 'Yeni Teknisyen', role: 'TECHNICIAN', specialty: 'ELECTRICAL', active: true };
    usersApi.createUser.mockResolvedValue(created);
    renderApp('/users', supervisor);
    await screen.findByText(operator.fullName);

    await userEvent.click(screen.getByRole('button', { name: tr.users.add }));
    const dialog = screen.getByRole('dialog');
    await userEvent.type(within(dialog).getByLabelText(tr.users.username), 'newtech');
    await userEvent.type(within(dialog).getByLabelText(tr.users.password), 'Password1');
    await userEvent.type(within(dialog).getByLabelText(tr.users.fullName), 'Yeni Teknisyen');
    await userEvent.selectOptions(within(dialog).getByLabelText(tr.users.role), 'TECHNICIAN');
    await userEvent.selectOptions(within(dialog).getByLabelText(tr.users.specialty), 'ELECTRICAL');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));

    expect(usersApi.createUser).toHaveBeenCalledWith({
      username: 'newtech', password: 'Password1', fullName: 'Yeni Teknisyen', role: 'TECHNICIAN', specialty: 'ELECTRICAL',
    });
    expect(await screen.findByText('Yeni Teknisyen')).toBeInTheDocument();
    expect(screen.getByText(tr.users.created)).toBeInTheDocument();
  });

  it('validates empty fields before calling the API', async () => {
    renderApp('/users', supervisor);
    await screen.findByText(operator.fullName);

    await userEvent.click(screen.getByRole('button', { name: tr.users.add }));
    await userEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: tr.common.save }));

    expect(usersApi.createUser).not.toHaveBeenCalled();
    expect(screen.getAllByText(tr.fieldErrors.NotBlank).length).toBeGreaterThan(0);
  });

  it('shows the server error next to the field (duplicate username)', async () => {
    usersApi.createUser.mockRejectedValue(
      apiError(400, 'VALIDATION_ERROR', [{ field: 'username', code: 'Duplicate', message: 'taken' }]),
    );
    renderApp('/users', supervisor);
    await screen.findByText(operator.fullName);

    await userEvent.click(screen.getByRole('button', { name: tr.users.add }));
    const dialog = screen.getByRole('dialog');
    await userEvent.type(within(dialog).getByLabelText(tr.users.username), 'operator1');
    await userEvent.type(within(dialog).getByLabelText(tr.users.password), 'Password1');
    await userEvent.type(within(dialog).getByLabelText(tr.users.fullName), 'Ahmet');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));

    expect(await within(dialog).findByText(tr.fieldErrors.Duplicate)).toBeInTheDocument();
  });

  it('deactivates a user after confirmation', async () => {
    usersApi.deactivateUser.mockResolvedValue({ ...operator, active: false });
    renderApp('/users', supervisor);
    const row = (await screen.findByText(operator.fullName)).closest('tr');

    await userEvent.click(within(row).getByRole('button', { name: tr.users.deactivate }));
    const dialog = screen.getByRole('dialog');
    expect(dialog).toHaveTextContent(operator.fullName);
    await userEvent.click(within(dialog).getByRole('button', { name: tr.users.deactivate }));

    expect(usersApi.deactivateUser).toHaveBeenCalledWith(operator.id);
    expect(await screen.findByText(tr.users.deactivated)).toBeInTheDocument();
    expect(within(row).getByText(tr.users.inactive)).toBeInTheDocument();
  });

  it('sets a new password', async () => {
    usersApi.changePassword.mockResolvedValue();
    renderApp('/users', supervisor);
    const row = (await screen.findByText(operator.fullName)).closest('tr');

    await userEvent.click(within(row).getByRole('button', { name: tr.users.resetPassword }));
    const dialog = screen.getByRole('dialog');
    await userEvent.type(within(dialog).getByLabelText(tr.users.newPassword), 'NewPassword1');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));

    expect(usersApi.changePassword).toHaveBeenCalledWith(operator.id, 'NewPassword1');
    expect(await screen.findByText(tr.users.passwordChanged)).toBeInTheDocument();
  });
});
