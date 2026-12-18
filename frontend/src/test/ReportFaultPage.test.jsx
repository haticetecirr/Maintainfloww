import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as equipmentApi from '../api/equipment';
import * as workOrderApi from '../api/workOrders';
import { tr } from '../i18n/tr';
import { cnc, fault, press } from './faultFixtures';
import { apiError, operator, renderApp } from './utils';

vi.mock('../api/equipment');
vi.mock('../api/workOrders');

async function fillForm() {
  await userEvent.type(screen.getByLabelText(tr.faults.equipmentSearch), 'prs-01');
  await userEvent.type(screen.getByLabelText(tr.faults.title), 'Koç inmiyor');
  await userEvent.type(screen.getByLabelText(tr.faults.description), 'Hidrolik basınç düşük');
  await userEvent.click(screen.getByLabelText(tr.impacts.STOPPED));
}

describe('ReportFaultPage (UC-5, FR-7 to FR-9)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    equipmentApi.listEquipment.mockResolvedValue([cnc, press]);
    workOrderApi.listWorkOrders.mockResolvedValue([]);
  });

  it('lists only active equipment and finds it by typing part of the code (NFR-8)', async () => {
    renderApp('/faults/new', operator);
    await screen.findByRole('option', { name: /PRS-01/ });
    expect(equipmentApi.listEquipment).toHaveBeenCalledWith({ active: true });

    await userEvent.type(screen.getByLabelText(tr.faults.equipmentSearch), 'cnc');
    const select = screen.getByLabelText(tr.faults.equipment);
    expect(within(select).queryByRole('option', { name: /PRS-01/ })).not.toBeInTheDocument();
    expect(within(select).getByRole('option', { name: /CNC-01/ })).toBeInTheDocument();
  });

  it('shows open faults on the chosen machine before sending (FR-9)', async () => {
    workOrderApi.listWorkOrders.mockResolvedValue([fault({ id: 15, title: 'Yağ kaçağı', status: 'ASSIGNED' })]);
    renderApp('/faults/new', operator);
    await screen.findByRole('option', { name: /PRS-01/ });

    await userEvent.selectOptions(screen.getByLabelText(tr.faults.equipment), '2');

    expect(await screen.findByText(tr.faults.openOnMachine(1))).toBeInTheDocument();
    expect(screen.getByText('Yağ kaçağı')).toBeInTheDocument();
    expect(workOrderApi.listWorkOrders).toHaveBeenCalledWith({ equipmentId: '2', type: 'FAULT', active: true });
  });

  it('sends the report with the photo and shows the suggested priority (FR-7, FR-8, FR-12)', async () => {
    workOrderApi.reportFault.mockResolvedValue(fault({ id: 42 }));
    renderApp('/faults/new', operator);
    await screen.findByRole('option', { name: /PRS-01/ });

    await fillForm();
    await userEvent.click(screen.getByLabelText(tr.common.yes));
    const photo = new File(['x'], 'ariza.jpg', { type: 'image/jpeg' });
    await userEvent.upload(screen.getByLabelText(tr.faults.photo), photo);
    await userEvent.click(screen.getByRole('button', { name: tr.faults.submit }));

    expect(workOrderApi.reportFault).toHaveBeenCalledWith({
      equipmentId: 2, title: 'Koç inmiyor', description: 'Hidrolik basınç düşük', impact: 'STOPPED', safetyRisk: true,
    }, photo);
    expect(await screen.findByText(tr.faults.sent(42))).toBeInTheDocument();
    expect(screen.getByText(tr.priorities.URGENT)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: tr.faults.goMyReports })).toBeInTheDocument();
  });

  it('validates required fields and the photo type before calling the API (NFR-4)', async () => {
    renderApp('/faults/new', operator);
    await screen.findByRole('option', { name: /PRS-01/ });

    await userEvent.upload(screen.getByLabelText(tr.faults.photo),
      new File(['x'], 'belge.pdf', { type: 'application/pdf' }), { applyAccept: false });
    await userEvent.click(screen.getByRole('button', { name: tr.faults.submit }));

    expect(workOrderApi.reportFault).not.toHaveBeenCalled();
    // equipment, title, description and impact ("Bu alan zorunludur.")
    expect(screen.getAllByText(tr.fieldErrors.NotBlank).length).toBe(4);
    expect(screen.getByText(tr.faults.photoInvalid)).toBeInTheDocument();
  });

  it('shows server errors in Turkish (wrong file content, inactive equipment)', async () => {
    workOrderApi.reportFault
      .mockRejectedValueOnce(apiError(400, 'INVALID_FILE'))
      .mockRejectedValueOnce(apiError(400, 'VALIDATION_ERROR',
        [{ field: 'equipmentId', code: 'InactiveEquipment', message: 'x' }]));
    renderApp('/faults/new', operator);
    await screen.findByRole('option', { name: /PRS-01/ });
    await fillForm();

    await userEvent.click(screen.getByRole('button', { name: tr.faults.submit }));
    expect(await screen.findByText(tr.errors.INVALID_FILE)).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: tr.faults.submit }));
    expect(await screen.findByText(tr.fieldErrors.InactiveEquipment)).toBeInTheDocument();
  });

  it('preselects the machine from the address, e.g. from the equipment page', async () => {
    renderApp('/faults/new?equipmentId=1', operator);
    await screen.findByRole('option', { name: /CNC-01/ });
    await waitFor(() => expect(screen.getByLabelText(tr.faults.equipment)).toHaveValue('1'));
  });
});
