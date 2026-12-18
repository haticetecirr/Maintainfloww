import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as workOrderApi from '../api/workOrders';
import { tr } from '../i18n/tr';
import { apiError, operator, renderApp, supervisor, technician } from './utils';
import { detail, history, workOrder } from './workOrderFixtures';

vi.mock('../api/workOrders');

const otherTechnician = { ...technician, id: 5, username: 'tech2', fullName: 'Burak Eren' };

/** The work order the page shows; each test sets the status it needs. */
function show(wo, record = {}, events = history) {
  workOrderApi.getWorkOrder.mockResolvedValue(detail(wo, record));
  workOrderApi.getHistory.mockResolvedValue(events);
}

const button = (name) => screen.findByRole('button', { name });

describe('WorkOrderDetailPage (UC-9, UC-10, UC-15, FR-17 to FR-21, FR-32)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it('shows what the technician needs and the status history (FR-19, FR-32)', async () => {
    show(workOrder({ status: 'IN_PROGRESS' }), {}, [...history,
      { id: 3, action: 'STATUS_CHANGED', timestamp: '2026-12-18T09:00:00', userName: 'Cem Yavuz', userRole: 'TECHNICIAN',
        oldValue: 'ASSIGNED', newValue: 'IN_PROGRESS', reason: null },
      { id: 4, action: 'STATUS_CHANGED', timestamp: '2026-12-18T10:00:00', userName: 'Cem Yavuz', userRole: 'TECHNICIAN',
        oldValue: 'IN_PROGRESS', newValue: 'ON_HOLD', reason: 'Parça bekleniyor' }]);
    renderApp('/work-orders/31', technician);

    expect(await screen.findByRole('heading', { name: tr.workOrders.detailTitle(31) })).toBeInTheDocument();
    expect(screen.getByText('Motor gövdesi çok sıcak')).toBeInTheDocument();
    expect(screen.getByText('Montaj Holü')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'KNV-02' })).toBeInTheDocument();

    const timeline = screen.getByRole('heading', { name: tr.workOrders.history }).closest('.card');
    expect(within(timeline).getByText(tr.auditActions.CREATED)).toBeInTheDocument();
    expect(within(timeline).getAllByText(/Atandı → Devam ediyor|Devam ediyor → Beklemede/)).toHaveLength(2);
    expect(within(timeline).getByText(/Gerekçe: Parça bekleniyor/)).toBeInTheDocument();
    expect(within(timeline).getAllByText(/Cem Yavuz \(Teknisyen\)/)).toHaveLength(2);
  });

  it('the assigned technician starts the work with one tap', async () => {
    show(workOrder({ status: 'ASSIGNED' }));
    workOrderApi.changeStatus.mockResolvedValue(workOrder({ status: 'IN_PROGRESS' }));
    renderApp('/work-orders/31', technician);

    await userEvent.click(await button(tr.workOrders.start));

    expect(workOrderApi.changeStatus).toHaveBeenCalledWith('31', 'start', { reason: null, version: 2 });
    expect(await screen.findByText(tr.workOrders.started)).toBeInTheDocument();
    expect(workOrderApi.getWorkOrder).toHaveBeenCalledTimes(2);
  });

  it('completing checks the work record first (FR-21)', async () => {
    show(workOrder({ status: 'IN_PROGRESS' }));
    renderApp('/work-orders/31', technician);

    await userEvent.click(await button(tr.workOrders.complete));
    expect(screen.getAllByText(tr.workOrders.required)).toHaveLength(3);
    expect(screen.getByText(tr.workOrders.partsRequired)).toBeInTheDocument();
    expect(workOrderApi.saveWorkRecord).not.toHaveBeenCalled();
    expect(workOrderApi.changeStatus).not.toHaveBeenCalled();
  });

  it('saves the work record with parts and completes the work (FR-20, FR-21)', async () => {
    const wo = workOrder({ status: 'IN_PROGRESS' });
    show(wo);
    workOrderApi.saveWorkRecord.mockResolvedValue(detail({ ...wo, version: 3 }));
    workOrderApi.changeStatus.mockResolvedValue({ ...wo, status: 'COMPLETED' });
    renderApp('/work-orders/31', technician);

    await userEvent.type(await screen.findByLabelText(tr.workOrders.findings), 'Fan kapağı tıkalı');
    await userEvent.type(screen.getByLabelText(tr.workOrders.actionsTaken), 'Temizlendi, rulman değişti');
    await userEvent.click(screen.getByRole('button', { name: tr.workOrders.addPart }));
    await userEvent.type(screen.getByLabelText(`${tr.workOrders.partName} 1`), 'Rulman 6204');
    await userEvent.type(screen.getByLabelText(`${tr.workOrders.quantity} 1`), '2,5');
    await userEvent.type(screen.getByLabelText(tr.workOrders.completionNote), 'Motor normal');
    await userEvent.click(screen.getByRole('button', { name: tr.workOrders.complete }));

    expect(workOrderApi.saveWorkRecord).toHaveBeenCalledWith(31, {
      findings: 'Fan kapağı tıkalı', actionsTaken: 'Temizlendi, rulman değişti', completionNote: 'Motor normal',
      noPartsUsed: false, parts: [{ name: 'Rulman 6204', code: '', quantity: 2.5, unit: 'adet' }], version: 2,
    });
    // The new version from the save is used for "complete" (NFR-12).
    await waitFor(() => expect(workOrderApi.changeStatus).toHaveBeenCalledWith(31, 'complete', { version: 3 }));
    expect(await screen.findByText(tr.workOrders.completed)).toBeInTheDocument();
  });

  it('saves a draft before starting, with "No parts used" (FR-20)', async () => {
    const wo = workOrder({ status: 'ASSIGNED' });
    show(wo);
    workOrderApi.saveWorkRecord.mockResolvedValue(detail({ ...wo, version: 3 }, { findings: 'Taslak', noPartsUsed: true }));
    renderApp('/work-orders/31', technician);

    await userEvent.type(await screen.findByLabelText(tr.workOrders.findings), 'Taslak');
    await userEvent.click(screen.getByLabelText(tr.workOrders.noPartsUsed));
    expect(screen.queryByRole('button', { name: tr.workOrders.complete })).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: tr.workOrders.saveDraft }));

    expect(workOrderApi.saveWorkRecord).toHaveBeenCalledWith(31, expect.objectContaining({
      findings: 'Taslak', noPartsUsed: true, parts: [], version: 2,
    }));
    expect(await screen.findByText(tr.workOrders.draftSaved)).toBeInTheDocument();
  });

  it('putting on hold needs a reason', async () => {
    show(workOrder({ status: 'IN_PROGRESS' }));
    workOrderApi.changeStatus.mockResolvedValue(workOrder({ status: 'ON_HOLD' }));
    renderApp('/work-orders/31', technician);

    await userEvent.click(await button(tr.workOrders.hold));
    const dialog = screen.getByRole('dialog');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.workOrders.hold }));
    expect(within(dialog).getByText(tr.faults.reasonRequired)).toBeInTheDocument();
    expect(workOrderApi.changeStatus).not.toHaveBeenCalled();

    await userEvent.type(within(dialog).getByLabelText(tr.faults.reason), 'Yedek parça bekleniyor');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.workOrders.hold }));
    expect(workOrderApi.changeStatus).toHaveBeenCalledWith('31', 'hold', { reason: 'Yedek parça bekleniyor', version: 2 });
    expect(await screen.findByText(tr.workOrders.held)).toBeInTheDocument();
  });

  it('the supervisor checks the work record and closes or sends back (UC-10)', async () => {
    show(workOrder({ status: 'COMPLETED' }), {
      findings: 'Fan kapağı tıkalı', actionsTaken: 'Temizlendi', completionNote: 'Normal',
      parts: [{ id: 1, name: 'Rulman 6204', code: 'RLM-6204', quantity: 2, unit: 'adet' }],
    });
    workOrderApi.changeStatus.mockResolvedValue(workOrder({ status: 'CLOSED' }));
    renderApp('/work-orders/31', supervisor);

    expect(await screen.findByText('Rulman 6204 (RLM-6204) – 2 adet')).toBeInTheDocument();
    expect(screen.queryByLabelText(tr.workOrders.findings)).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: tr.workOrders.start })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: tr.workOrders.sendBack }));
    let dialog = screen.getByRole('dialog');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.cancel }));

    await userEvent.click(screen.getByRole('button', { name: tr.workOrders.close }));
    dialog = screen.getByRole('dialog');
    expect(within(dialog).getByText(tr.workOrders.closeConfirm)).toBeInTheDocument();
    await userEvent.click(within(dialog).getByRole('button', { name: tr.workOrders.close }));
    expect(workOrderApi.changeStatus).toHaveBeenCalledWith('31', 'close', { reason: null, version: 2 });
    expect(await screen.findByText(tr.workOrders.closed)).toBeInTheDocument();
  });

  it('the supervisor reopens with a reason; who, when and why are shown (FR-18)', async () => {
    show(workOrder({ status: 'CLOSED' }));
    workOrderApi.changeStatus.mockResolvedValue(workOrder({ status: 'ASSIGNED', reopenCount: 1 }));
    renderApp('/work-orders/31', supervisor);

    await userEvent.click(await button(tr.workOrders.reopen));
    const dialog = screen.getByRole('dialog');
    await userEvent.type(within(dialog).getByLabelText(tr.faults.reason), 'Arıza tekrarladı');

    workOrderApi.getWorkOrder.mockResolvedValue(detail(workOrder({ status: 'ASSIGNED', reopenCount: 1, version: 3 })));
    workOrderApi.getHistory.mockResolvedValue([...history, {
      id: 9, action: 'REOPENED', timestamp: '2026-12-18T14:00:00', userName: 'Serkan Uçar', userRole: 'SUPERVISOR',
      oldValue: 'CLOSED', newValue: 'ASSIGNED', reason: 'Arıza tekrarladı',
    }]);
    await userEvent.click(within(dialog).getByRole('button', { name: tr.workOrders.reopen }));

    expect(workOrderApi.changeStatus).toHaveBeenCalledWith('31', 'reopen', { reason: 'Arıza tekrarladı', version: 2 });
    expect(await screen.findByText(tr.workOrders.reopened)).toBeInTheDocument();
    expect(screen.getByText(tr.faults.reopened(1))).toBeInTheDocument();
    expect(screen.getByText(/Son açılış: Serkan Uçar, 18\.12\.2026 14:00\. Gerekçe: Arıza tekrarladı/)).toBeInTheDocument();
  });

  it('shows the server error when the action is no longer allowed', async () => {
    show(workOrder({ status: 'ASSIGNED' }));
    workOrderApi.changeStatus.mockRejectedValue(apiError(409, 'INVALID_TRANSITION'));
    renderApp('/work-orders/31', technician);

    await userEvent.click(await button(tr.workOrders.start));
    expect(await screen.findByText(tr.errors.INVALID_TRANSITION)).toBeInTheDocument();
  });

  it('operators and other technicians only read (SRS Section 4)', async () => {
    for (const user of [operator, otherTechnician]) {
      show(workOrder({ status: 'IN_PROGRESS' }));
      const { unmount } = renderApp('/work-orders/31', user);
      expect(await screen.findByText(tr.workOrders.emptyRecord)).toBeInTheDocument();
      expect(screen.queryByRole('button', { name: tr.workOrders.hold })).not.toBeInTheDocument();
      expect(screen.queryByRole('button', { name: tr.workOrders.complete })).not.toBeInTheDocument();
      expect(screen.queryByLabelText(tr.workOrders.findings)).not.toBeInTheDocument();
      unmount();
    }
  });
});
