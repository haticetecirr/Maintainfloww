import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as maintenanceApi from '../api/maintenance';
import * as userApi from '../api/users';
import * as workOrderApi from '../api/workOrders';
import { tr } from '../i18n/tr';
import { todayIso } from '../pages/maintenance/maintenanceUtils';
import { planned, postponed } from './maintenanceFixtures';
import { apiError, operator, renderApp, supervisor } from './utils';

vi.mock('../api/maintenance');
vi.mock('../api/workOrders');
vi.mock('../api/users');
vi.mock('../api/notifications', () => ({ getUnreadCount: vi.fn(async () => 0) }));

const late = postponed();
const interrupted = postponed(
  { originalPlannedDate: '2026-12-18', plannedDate: '2026-12-22', daysLate: 0, interruptedById: 14,
    interruptedByTitle: 'Hidrolik hortum patladı' },
  { id: 13, equipmentCode: 'PRS-05', equipmentName: 'Hidrolik Pres 5', status: 'ON_HOLD', overdue: false,
    plannedDate: '2026-12-22', technicianName: 'Tolga Işık' },
);

describe('Planned maintenance page (FR-23, FR-24, FR-26, FR-27)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    maintenanceApi.listPostponed.mockResolvedValue([late, interrupted]);
    maintenanceApi.changePlannedDate.mockResolvedValue(planned({ plannedDate: '2027-01-05' }));
    workOrderApi.listWorkOrders.mockResolvedValue([planned({ id: 42, status: 'OPEN', overdue: false, technicianName: null })]);
    userApi.listTechnicians.mockResolvedValue([
      { id: 5, fullName: 'Volkan Sarı', specialty: 'MECHANICAL', openWorkOrderCount: 1 },
    ]);
  });

  it('shows postponed maintenance with original and new date, delay and the urgent work order (FR-26, FR-27)', async () => {
    renderApp('/postponed', operator);
    const lateRow = (await screen.findByText('KRB-05')).closest('tr');
    expect(within(lateRow).getByText('15.12.2026')).toBeInTheDocument();
    expect(within(lateRow).getByText(tr.maintenance.daysLate(3))).toBeInTheDocument();
    expect(within(lateRow).getByText(tr.maintenance.notRescheduled)).toBeInTheDocument();
    expect(within(lateRow).getByText(tr.faults.overdue)).toBeInTheDocument();

    const pausedRow = screen.getByText('PRS-05').closest('tr');
    expect(within(pausedRow).getByText('18.12.2026')).toBeInTheDocument();
    expect(within(pausedRow).getByText('22.12.2026')).toBeInTheDocument();
    expect(within(pausedRow).getByRole('link', { name: '#14 Hidrolik hortum patladı' }))
      .toHaveAttribute('href', '/work-orders/14');
    expect(within(pausedRow).getByText(tr.workOrderStatus.ON_HOLD)).toBeInTheDocument();
  });

  it('only the supervisor can set a new date or see the assignment tab', async () => {
    renderApp('/postponed', operator);
    await screen.findByText('KRB-05');
    expect(screen.queryByRole('button', { name: tr.maintenance.newDate })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: tr.maintenance.openTab })).not.toBeInTheDocument();
  });

  it('the supervisor sets a new planned date (FR-27)', async () => {
    renderApp('/postponed', supervisor);
    const row = (await screen.findByText('KRB-05')).closest('tr');
    await userEvent.click(within(row).getByRole('button', { name: tr.maintenance.newDate }));
    const dialog = screen.getByRole('dialog');

    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));
    expect(within(dialog).getByText(tr.maintenance.dateRequired)).toBeInTheDocument();
    expect(maintenanceApi.changePlannedDate).not.toHaveBeenCalled();

    const input = within(dialog).getByLabelText(tr.maintenance.newDate);
    expect(input).toHaveAttribute('min', todayIso());
    await userEvent.type(input, '2020-01-01');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));
    expect(within(dialog).getByText(tr.fieldErrors.PastDate)).toBeInTheDocument();

    await userEvent.clear(input);
    await userEvent.type(input, '2099-01-05');
    await userEvent.type(within(dialog).getByLabelText(tr.maintenance.reasonOptional), 'Parça bekleniyor');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));

    expect(maintenanceApi.changePlannedDate).toHaveBeenCalledWith(41,
      { plannedDate: '2099-01-05', reason: 'Parça bekleniyor', version: 3 });
    expect(await screen.findByText(tr.maintenance.dateChanged('05.01.2099'))).toBeInTheDocument();
    expect(maintenanceApi.listPostponed).toHaveBeenCalledTimes(2);
  });

  it('shows the server error next to the date', async () => {
    maintenanceApi.changePlannedDate.mockRejectedValue(
      apiError(400, 'VALIDATION_ERROR', [{ field: 'plannedDate', code: 'SameDate', message: 'same' }]));
    renderApp('/postponed', supervisor);
    const row = (await screen.findByText('KRB-05')).closest('tr');
    await userEvent.click(within(row).getByRole('button', { name: tr.maintenance.newDate }));
    const dialog = screen.getByRole('dialog');
    await userEvent.type(within(dialog).getByLabelText(tr.maintenance.newDate), '2099-02-01');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));
    expect(await within(dialog).findByText(tr.fieldErrors.SameDate)).toBeInTheDocument();
  });

  it('the supervisor assigns a planned work order created by the daily job (FR-23)', async () => {
    workOrderApi.assignWorkOrder.mockResolvedValue(planned({ id: 42, status: 'ASSIGNED' }));
    renderApp('/postponed', supervisor);
    await screen.findByText('KRB-05');
    await userEvent.click(screen.getByRole('button', { name: tr.maintenance.openTab }));
    expect(workOrderApi.listWorkOrders).toHaveBeenLastCalledWith({ type: 'PLANNED', status: ['OPEN'] });

    const row = (await screen.findByText('#42')).closest('tr');
    await userEvent.click(within(row).getByRole('button', { name: tr.faults.assign }));
    const dialog = await screen.findByRole('dialog');
    await userEvent.click(await within(dialog).findByLabelText(/Volkan Sarı/));
    await userEvent.click(within(dialog).getByRole('button', { name: tr.faults.assign }));
    expect(workOrderApi.assignWorkOrder).toHaveBeenCalledWith(42,
      expect.objectContaining({ technicianId: 5, version: 3 }));
    expect(await screen.findByText(tr.faults.assigned)).toBeInTheDocument();
  });

  it('every role sees all planned maintenance still to do', async () => {
    renderApp('/postponed', operator);
    await screen.findByText('KRB-05');
    await userEvent.click(screen.getByRole('button', { name: tr.maintenance.allTab }));
    expect(workOrderApi.listWorkOrders).toHaveBeenLastCalledWith(
      { type: 'PLANNED', status: ['OPEN', 'ASSIGNED', 'IN_PROGRESS', 'ON_HOLD'] });
    expect(await screen.findByText('#42')).toBeInTheDocument();
  });

  it('shows an empty message', async () => {
    maintenanceApi.listPostponed.mockResolvedValue([]);
    renderApp('/postponed', operator);
    expect(await screen.findByText(tr.maintenance.postponedEmpty)).toBeInTheDocument();
  });
});
