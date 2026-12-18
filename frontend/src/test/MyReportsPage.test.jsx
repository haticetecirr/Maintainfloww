import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as workOrderApi from '../api/workOrders';
import { tr } from '../i18n/tr';
import { detailOf, fault } from './faultFixtures';
import { operator, renderApp, technician } from './utils';

vi.mock('../api/workOrders');

const mine = fault({
  id: 31, title: 'Bant kayıyor', status: 'ASSIGNED', priority: 'MEDIUM', reporterId: operator.id,
  technicianId: 3, technicianName: 'Cem Yavuz', overdue: true, impact: 'SLOWED',
});
const others = fault({ id: 32, title: 'Lamba yanmıyor', reporterId: 50, reporterName: 'Ayşe Polat', priority: 'LOW' });

describe('MyReportsPage (UC-6, FR-10)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    workOrderApi.listWorkOrders.mockImplementation(async (f) => (f.mine ? [mine] : [mine, others]));
  });

  it('shows own reports with status, priority, technician, target date and overdue label', async () => {
    renderApp('/my-reports', operator);

    const row = (await screen.findByText('Bant kayıyor')).closest('tr');
    expect(workOrderApi.listWorkOrders).toHaveBeenCalledWith({ mine: true, type: 'FAULT' });
    expect(within(row).getByText(tr.workOrderStatus.ASSIGNED)).toBeInTheDocument();
    expect(within(row).getByText(tr.priorities.MEDIUM)).toBeInTheDocument();
    expect(within(row).getByText('Cem Yavuz')).toBeInTheDocument();
    expect(within(row).getByText('19.12.2026 08:30')).toBeInTheDocument();
    expect(within(row).getByText(tr.faults.overdue)).toBeInTheDocument();
  });

  it('shows all open faults read-only', async () => {
    renderApp('/my-reports', operator);
    await screen.findByText('Bant kayıyor');

    await userEvent.click(screen.getByRole('button', { name: tr.faults.allOpenTab }));

    expect(await screen.findByText('Lamba yanmıyor')).toBeInTheDocument();
    expect(workOrderApi.listWorkOrders).toHaveBeenLastCalledWith({ type: 'FAULT', active: true });
    expect(screen.getByText(tr.faults.readOnlyHint)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: tr.faults.assign })).not.toBeInTheDocument();
  });

  it('operator comments on own report but not on others (FR-10)', async () => {
    workOrderApi.getWorkOrder.mockImplementation(async (id) => detailOf(id === 31 ? mine : others));
    workOrderApi.addComment.mockResolvedValue({
      id: 1, authorId: operator.id, authorName: operator.fullName, authorRole: 'OPERATOR',
      text: 'Hâlâ sızdırıyor', createdAt: '2026-12-18T10:00:00',
    });
    renderApp('/my-reports', operator);
    const row = (await screen.findByText('Bant kayıyor')).closest('tr');

    await userEvent.click(within(row).getByRole('button', { name: tr.faults.details }));
    const dialog = await screen.findByRole('dialog');
    expect(await within(dialog).findByText('Hidrolik basınç düşük')).toBeInTheDocument();
    await userEvent.type(within(dialog).getByLabelText(tr.faults.addComment), 'Hâlâ sızdırıyor');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.faults.commentSend }));
    expect(workOrderApi.addComment).toHaveBeenCalledWith(31, 'Hâlâ sızdırıyor');
    expect(await within(dialog).findByText('Hâlâ sızdırıyor')).toBeInTheDocument();
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.close }));

    await userEvent.click(screen.getByRole('button', { name: tr.faults.allOpenTab }));
    const otherRow = (await screen.findByText('Lamba yanmıyor')).closest('tr');
    await userEvent.click(within(otherRow).getByRole('button', { name: tr.faults.details }));
    const otherDialog = await screen.findByRole('dialog');
    await within(otherDialog).findByText('Hidrolik basınç düşük');
    expect(within(otherDialog).queryByLabelText(tr.faults.addComment)).not.toBeInTheDocument();
  });

  it('is only for operators', async () => {
    renderApp('/my-reports', technician);
    expect(await screen.findByText(tr.forbidden.title)).toBeInTheDocument();
  });
});
