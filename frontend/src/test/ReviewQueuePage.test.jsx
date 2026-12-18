import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as usersApi from '../api/users';
import * as workOrderApi from '../api/workOrders';
import { tr } from '../i18n/tr';
import { fault } from './faultFixtures';
import { apiError, operator, renderApp, supervisor } from './utils';

vi.mock('../api/workOrders');
vi.mock('../api/users');

const urgent = fault({ id: 21, title: 'Koç inmiyor', priority: 'URGENT', version: 0 });
const assigned = fault({
  id: 22, title: 'Bant kayıyor', status: 'IN_PROGRESS', priority: 'MEDIUM', technicianId: 3,
  technicianName: 'Cem Yavuz', version: 4,
});
const technicians = [
  { id: 3, fullName: 'Cem Yavuz', specialty: 'MECHANICAL', openWorkOrderCount: 2 },
  { id: 6, fullName: 'Gökhan Ateş', specialty: 'ELECTRICAL', openWorkOrderCount: 0 },
];

async function openRow(title) {
  return (await screen.findByText(title)).closest('tr');
}

describe('ReviewQueuePage (UC-7, UC-8, FR-11 to FR-16, FR-26)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    workOrderApi.listWorkOrders.mockImplementation(async (f) => (f.status.includes('OPEN') ? [urgent] : [assigned]));
    usersApi.listTechnicians.mockResolvedValue(technicians);
  });

  it('lists new reports with reporter, priority and actions', async () => {
    renderApp('/review', supervisor);
    const row = await openRow('Koç inmiyor');
    expect(workOrderApi.listWorkOrders).toHaveBeenCalledWith({ type: 'FAULT', status: ['OPEN'] });
    expect(within(row).getByText('Ahmet Yılmaz')).toBeInTheDocument();
    expect(within(row).getByText(tr.priorities.URGENT)).toBeInTheDocument();
    expect(within(row).getByRole('button', { name: tr.faults.reject })).toBeInTheDocument();
  });

  it('assigns a technician chosen by specialty and workload (FR-14)', async () => {
    workOrderApi.assignWorkOrder.mockResolvedValue({ ...urgent, status: 'ASSIGNED' });
    renderApp('/review', supervisor);
    const row = await openRow('Koç inmiyor');

    await userEvent.click(within(row).getByRole('button', { name: tr.faults.assign }));
    const dialog = screen.getByRole('dialog');
    expect(await within(dialog).findByText(/Elektrik · 0 açık iş/)).toBeInTheDocument();
    expect(within(dialog).queryByLabelText(tr.faults.reason)).not.toBeInTheDocument();
    await userEvent.click(within(dialog).getByLabelText(/Gökhan Ateş/));
    await userEvent.click(within(dialog).getByRole('button', { name: tr.faults.assign }));

    expect(workOrderApi.assignWorkOrder).toHaveBeenCalledWith(21,
      { technicianId: 6, reason: null, version: 0, confirmPausePm: false });
    expect(await screen.findByText(tr.faults.assigned)).toBeInTheDocument();
  });

  it('asks for confirmation when an urgent fault would pause planned maintenance (FR-26)', async () => {
    const conflict = apiError(409, 'PM_CONFLICT');
    conflict.response.data.details = { workOrderId: 77, equipmentCode: 'KMP-01', equipmentName: 'Kompresör 1' };
    workOrderApi.assignWorkOrder
      .mockRejectedValueOnce(conflict)
      .mockResolvedValueOnce({ ...urgent, status: 'ASSIGNED' });

    renderApp('/review', supervisor);
    const row = await openRow('Koç inmiyor');
    await userEvent.click(within(row).getByRole('button', { name: tr.faults.assign }));
    await userEvent.click(await within(screen.getByRole('dialog')).findByLabelText(/Cem Yavuz/));
    await userEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: tr.faults.assign }));

    const confirm = await screen.findByRole('dialog', { name: tr.faults.pmConflictTitle });
    expect(within(confirm).getByText(/KMP-01 Kompresör 1/)).toBeInTheDocument();
    await userEvent.click(within(confirm).getByRole('button', { name: tr.faults.pmConflictConfirm }));

    expect(workOrderApi.assignWorkOrder).toHaveBeenLastCalledWith(21,
      { technicianId: 3, reason: null, version: 0, confirmPausePm: true });
    expect(await screen.findByText(tr.faults.assigned)).toBeInTheDocument();
  });

  it('reassigning needs a reason (FR-15)', async () => {
    workOrderApi.assignWorkOrder.mockResolvedValue({ ...assigned, technicianId: 6 });
    renderApp('/review', supervisor);
    await openRow('Koç inmiyor');
    await userEvent.click(screen.getByRole('button', { name: tr.faults.activeTab }));
    const row = await openRow('Bant kayıyor');
    expect(workOrderApi.listWorkOrders).toHaveBeenLastCalledWith({ status: ['ASSIGNED', 'IN_PROGRESS', 'ON_HOLD'] });

    await userEvent.click(within(row).getByRole('button', { name: tr.faults.reassign }));
    const dialog = screen.getByRole('dialog');
    await userEvent.click(await within(dialog).findByLabelText(/Gökhan Ateş/));
    await userEvent.click(within(dialog).getByRole('button', { name: tr.faults.reassign }));
    expect(within(dialog).getByText(tr.faults.reasonRequired)).toBeInTheDocument();
    expect(workOrderApi.assignWorkOrder).not.toHaveBeenCalled();

    await userEvent.type(within(dialog).getByLabelText(tr.faults.reason), 'Elektrik arızası çıktı');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.faults.reassign }));
    expect(workOrderApi.assignWorkOrder).toHaveBeenCalledWith(22,
      { technicianId: 6, reason: 'Elektrik arızası çıktı', version: 4, confirmPausePm: false });
    expect(await screen.findByText(tr.faults.reassigned)).toBeInTheDocument();
  });

  it('changes the priority; on a new report the reason is optional (FR-12)', async () => {
    workOrderApi.changePriority.mockResolvedValue({ ...urgent, priority: 'HIGH' });
    renderApp('/review', supervisor);
    const row = await openRow('Koç inmiyor');

    await userEvent.click(within(row).getByRole('button', { name: tr.faults.changePriority }));
    const dialog = screen.getByRole('dialog');
    await userEvent.selectOptions(within(dialog).getByLabelText(tr.faults.priority), 'HIGH');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));

    expect(workOrderApi.changePriority).toHaveBeenCalledWith(21, { priority: 'HIGH', reason: null, version: 0 });
    expect(await screen.findByText(tr.faults.priorityChanged)).toBeInTheDocument();
  });

  it('rejects with a mandatory reason and shows a stale version message (FR-16, NFR-12)', async () => {
    workOrderApi.rejectWorkOrder.mockRejectedValue(apiError(409, 'CONCURRENT_MODIFICATION'));
    renderApp('/review', supervisor);
    const row = await openRow('Koç inmiyor');

    await userEvent.click(within(row).getByRole('button', { name: tr.faults.reject }));
    const dialog = screen.getByRole('dialog');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.faults.reject }));
    expect(within(dialog).getByText(tr.faults.reasonRequired)).toBeInTheDocument();
    expect(workOrderApi.rejectWorkOrder).not.toHaveBeenCalled();

    await userEvent.type(within(dialog).getByLabelText(tr.faults.reason), 'Mükerrer: #15 ile aynı');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.faults.reject }));
    expect(workOrderApi.rejectWorkOrder).toHaveBeenCalledWith(21, { reason: 'Mükerrer: #15 ile aynı', version: 0 });
    await waitFor(() => expect(within(dialog).getByText(tr.errors.CONCURRENT_MODIFICATION)).toBeInTheDocument());
  });

  it('is only for supervisors', async () => {
    renderApp('/review', operator);
    expect(await screen.findByText(tr.forbidden.title)).toBeInTheDocument();
  });
});
