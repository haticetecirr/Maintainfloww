import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as equipmentApi from '../api/equipment';
import { tr } from '../i18n/tr';
import { apiError, operator, renderApp, supervisor } from './utils';

vi.mock('../api/equipment');

const cnc = {
  id: 1, code: 'CNC-01', name: 'CNC Torna 1', category: 'CNC', location: 'Talaşlı İmalat Holü',
  brand: 'Mazak', model: 'QTN-200', serialNumber: 'SN-1', criticality: 'CRITICAL', maintenanceIntervalDays: 60,
  lastMaintenanceDate: '2026-11-01', nextMaintenanceDate: '2099-01-01', status: 'OUT_OF_ORDER', active: true,
  faultCount90Days: 2, repeatedFailure: true,
};
const press = {
  id: 2, code: 'PRS-01', name: 'Hidrolik Pres 1', category: 'PRESS', location: 'Pres Holü',
  brand: null, model: null, serialNumber: null, criticality: 'NORMAL', maintenanceIntervalDays: 45,
  lastMaintenanceDate: null, nextMaintenanceDate: '2020-01-01', status: 'RUNNING', active: true,
  faultCount90Days: 0, repeatedFailure: false,
};

describe('EquipmentListPage (UC-3, UC-4, FR-3, FR-4, FR-6)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    equipmentApi.listEquipment.mockResolvedValue([cnc, press]);
  });

  it('shows status, category, criticality, repeated failure and overdue maintenance with text labels', async () => {
    renderApp('/equipment', operator);

    const cncRow = (await screen.findByText('CNC-01')).closest('tr');
    expect(within(cncRow).getByText(tr.equipmentStatus.OUT_OF_ORDER)).toBeInTheDocument();
    expect(within(cncRow).getByText(tr.categories.CNC)).toBeInTheDocument();
    expect(within(cncRow).getByText(tr.criticality.CRITICAL)).toBeInTheDocument();
    expect(within(cncRow).getByText(tr.equipment.repeatedFailure)).toBeInTheDocument();
    expect(within(cncRow).getByText('01.01.2099')).toBeInTheDocument();

    const pressRow = screen.getByText('PRS-01').closest('tr');
    expect(within(pressRow).getByText(tr.equipmentStatus.RUNNING)).toBeInTheDocument();
    expect(within(pressRow).getByText(tr.equipment.overdue)).toBeInTheDocument();
  });

  it('asks only for active equipment by default', async () => {
    renderApp('/equipment', operator);
    await screen.findByText('CNC-01');
    expect(equipmentApi.listEquipment).toHaveBeenLastCalledWith({ q: '', category: '', status: '', active: true });
  });

  it('sends search text and filters to the server', async () => {
    renderApp('/equipment', operator);
    await screen.findByText('CNC-01');

    await userEvent.type(screen.getByLabelText(tr.equipment.search), 'cnc');
    await userEvent.selectOptions(screen.getByLabelText(tr.equipment.category), 'CNC');
    await userEvent.selectOptions(screen.getByLabelText(tr.equipment.status), 'OUT_OF_ORDER');

    await waitFor(() => expect(equipmentApi.listEquipment).toHaveBeenLastCalledWith(
      { q: 'cnc', category: 'CNC', status: 'OUT_OF_ORDER', active: true }));
  });

  it('operators cannot add, edit or deactivate equipment', async () => {
    renderApp('/equipment', operator);
    await screen.findByText('CNC-01');

    expect(screen.queryByRole('button', { name: tr.equipment.add })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: tr.common.edit })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: tr.equipment.deactivate })).not.toBeInTheDocument();
    expect(screen.queryByLabelText(tr.equipment.showInactive)).not.toBeInTheDocument();
  });

  it('supervisor can include inactive equipment', async () => {
    renderApp('/equipment', supervisor);
    await screen.findByText('CNC-01');

    await userEvent.click(screen.getByLabelText(tr.equipment.showInactive));

    await waitFor(() => expect(equipmentApi.listEquipment).toHaveBeenLastCalledWith(
      { q: '', category: '', status: '', active: '' }));
  });

  it('supervisor creates equipment; empty next date is left to the server', async () => {
    equipmentApi.createEquipment.mockResolvedValue({ ...press, id: 3, code: 'KMP-09', name: 'Kompresör 9' });
    renderApp('/equipment', supervisor);
    await screen.findByText('CNC-01');

    await userEvent.click(screen.getByRole('button', { name: tr.equipment.add }));
    const dialog = screen.getByRole('dialog');
    await userEvent.type(within(dialog).getByLabelText(tr.equipment.code), 'kmp-09');
    await userEvent.type(within(dialog).getByLabelText(tr.equipment.name), 'Kompresör 9');
    await userEvent.selectOptions(within(dialog).getByLabelText(tr.equipment.category), 'COMPRESSOR');
    await userEvent.type(within(dialog).getByLabelText(tr.equipment.location), 'Kompresör Odası');
    await userEvent.selectOptions(within(dialog).getByLabelText(tr.equipment.criticality), 'CRITICAL');
    await userEvent.type(within(dialog).getByLabelText(tr.equipment.interval), '90');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));

    expect(equipmentApi.createEquipment).toHaveBeenCalledWith({
      code: 'KMP-09', name: 'Kompresör 9', category: 'COMPRESSOR', location: 'Kompresör Odası',
      brand: null, model: null, serialNumber: null, criticality: 'CRITICAL', maintenanceIntervalDays: 90,
      lastMaintenanceDate: null, nextMaintenanceDate: null,
    });
    expect(await screen.findByText(tr.equipment.created)).toBeInTheDocument();
  });

  it('validates required fields before calling the API', async () => {
    renderApp('/equipment', supervisor);
    await screen.findByText('CNC-01');

    await userEvent.click(screen.getByRole('button', { name: tr.equipment.add }));
    await userEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: tr.common.save }));

    expect(equipmentApi.createEquipment).not.toHaveBeenCalled();
    expect(screen.getAllByText(tr.fieldErrors.NotBlank).length).toBeGreaterThan(0);
    expect(screen.getByText(tr.fieldErrors.Positive)).toBeInTheDocument();
  });

  it('shows a duplicate code error from the server next to the code field', async () => {
    equipmentApi.updateEquipment.mockRejectedValue(
      apiError(400, 'VALIDATION_ERROR', [{ field: 'code', code: 'Duplicate', message: 'used' }]),
    );
    renderApp('/equipment', supervisor);
    const row = (await screen.findByText('PRS-01')).closest('tr');

    await userEvent.click(within(row).getByRole('button', { name: tr.common.edit }));
    const dialog = screen.getByRole('dialog');
    const code = within(dialog).getByLabelText(tr.equipment.code);
    await userEvent.clear(code);
    await userEvent.type(code, 'CNC-01');
    await userEvent.click(within(dialog).getByRole('button', { name: tr.common.save }));

    expect(equipmentApi.updateEquipment).toHaveBeenCalledWith(2, expect.objectContaining({ code: 'CNC-01' }));
    expect(await within(dialog).findByText(tr.fieldErrors.Duplicate)).toBeInTheDocument();
  });

  it('deactivates after confirmation and shows the open work order rule as a Turkish message', async () => {
    equipmentApi.deactivateEquipment
      .mockResolvedValueOnce({ ...press, active: false })
      .mockRejectedValueOnce(apiError(400, 'VALIDATION_ERROR', [{ field: null, code: 'EquipmentOpenWorkOrders', message: 'x' }]));
    renderApp('/equipment', supervisor);

    const pressRow = (await screen.findByText('PRS-01')).closest('tr');
    await userEvent.click(within(pressRow).getByRole('button', { name: tr.equipment.deactivate }));
    await userEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: tr.equipment.deactivate }));
    expect(equipmentApi.deactivateEquipment).toHaveBeenCalledWith(2);
    expect(await screen.findByText(tr.equipment.deactivated)).toBeInTheDocument();

    const cncRow = screen.getByText('CNC-01').closest('tr');
    await userEvent.click(within(cncRow).getByRole('button', { name: tr.equipment.deactivate }));
    await userEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: tr.equipment.deactivate }));
    expect(await screen.findByText(tr.fieldErrors.EquipmentOpenWorkOrders)).toBeInTheDocument();
  });
});
