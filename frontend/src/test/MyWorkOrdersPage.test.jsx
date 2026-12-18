import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as workOrderApi from '../api/workOrders';
import { tr } from '../i18n/tr';
import { operator, renderApp, supervisor, technician } from './utils';
import { detail, history, workOrder } from './workOrderFixtures';

vi.mock('../api/workOrders');

const urgent = workOrder({ id: 31, title: 'Motor yanık kokuyor', priority: 'URGENT', status: 'IN_PROGRESS' });
const low = workOrder({ id: 32, title: 'Lamba yanmıyor', priority: 'LOW', overdue: true });
const done = workOrder({ id: 33, title: 'Kayış değişti', status: 'COMPLETED' });

describe('MyWorkOrdersPage and WorkOrdersPage (FR-17, FR-19)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    workOrderApi.listWorkOrders.mockImplementation(async (f) =>
      (f.status.includes('ASSIGNED') ? [urgent, low] : [done]));
    workOrderApi.getWorkOrder.mockResolvedValue(detail(urgent));
    workOrderApi.getHistory.mockResolvedValue(history);
  });

  it('a technician sees own active work orders in server order with overdue in red (FR-19, FR-24)', async () => {
    renderApp('/my-work-orders', technician);
    const rows = (await screen.findAllByRole('row')).slice(1);
    expect(workOrderApi.listWorkOrders).toHaveBeenCalledWith({ mine: true, status: ['ASSIGNED', 'IN_PROGRESS', 'ON_HOLD'] });
    expect(within(rows[0]).getByText('Motor yanık kokuyor')).toBeInTheDocument();
    expect(within(rows[1]).getByText(tr.faults.overdue)).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: tr.workOrders.myDoneTab }));
    expect(await screen.findByText('Kayış değişti')).toBeInTheDocument();
    expect(workOrderApi.listWorkOrders).toHaveBeenLastCalledWith({ mine: true, status: ['COMPLETED', 'CLOSED'] });
  });

  it('"Ayrıntılar" opens the work order page', async () => {
    renderApp('/my-work-orders', technician);
    const row = (await screen.findByText('Motor yanık kokuyor')).closest('tr');
    await userEvent.click(within(row).getByRole('button', { name: tr.faults.details }));
    expect(await screen.findByRole('heading', { name: tr.workOrders.detailTitle(31) })).toBeInTheDocument();
  });

  it('a supervisor starts with the completed work orders waiting for a check (UC-10)', async () => {
    renderApp('/work-orders', supervisor);
    expect(await screen.findByText('Kayış değişti')).toBeInTheDocument();
    expect(workOrderApi.listWorkOrders).toHaveBeenCalledWith({ status: ['COMPLETED'] });
    await userEvent.click(screen.getByRole('button', { name: tr.workOrders.closedTab }));
    expect(workOrderApi.listWorkOrders).toHaveBeenLastCalledWith({ status: ['CLOSED'] });
  });

  it('each list is only for its role', async () => {
    renderApp('/my-work-orders', operator);
    expect(await screen.findByText(tr.forbidden.title)).toBeInTheDocument();
  });

  it('a technician cannot open the supervisor list', async () => {
    renderApp('/work-orders', technician);
    expect(await screen.findByText(tr.forbidden.title)).toBeInTheDocument();
  });
});
