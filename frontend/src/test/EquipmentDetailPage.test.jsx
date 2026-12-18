import { screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as equipmentApi from '../api/equipment';
import { tr } from '../i18n/tr';
import { apiError, operator, renderApp, supervisor } from './utils';

vi.mock('../api/equipment');

const detail = {
  equipment: {
    id: 1, code: 'CNC-01', name: 'CNC Torna 1', category: 'CNC', location: 'Talaşlı İmalat Holü',
    brand: 'Mazak', model: 'QTN-200', serialNumber: 'SN-1', criticality: 'CRITICAL', maintenanceIntervalDays: 60,
    lastMaintenanceDate: '2026-11-01', nextMaintenanceDate: '2026-12-31', status: 'OUT_OF_ORDER', active: true,
    faultCount90Days: 2, repeatedFailure: true,
  },
  openWorkOrders: [
    { id: 12, type: 'FAULT', title: 'Motor durdu', impact: 'STOPPED', status: 'IN_PROGRESS', priority: 'URGENT',
      createdAt: '2026-12-16T08:30:00', plannedDate: null, completedAt: null, closedAt: null,
      reporterName: 'Ahmet Yılmaz', technicianName: 'Cem Yavuz', findings: null, actionsTaken: null,
      noPartsUsed: false, parts: [] },
  ],
  history: [
    { id: 7, type: 'FAULT', title: 'Rulman sesi', impact: 'SLOWED', status: 'CLOSED', priority: 'HIGH',
      createdAt: '2026-11-20T10:00:00', plannedDate: null, completedAt: '2026-11-20T15:00:00',
      closedAt: '2026-11-21T09:15:00', reporterName: 'Ayşe Polat', technicianName: 'Burak Eren',
      findings: 'Rulman aşınmış', actionsTaken: 'Rulman değiştirildi', noPartsUsed: false,
      parts: [{ name: 'Rulman', code: '6204', quantity: 2, unit: 'adet' }] },
    { id: 5, type: 'PLANNED', title: null, impact: null, status: 'CLOSED', priority: 'MEDIUM',
      createdAt: '2026-10-25T06:00:00', plannedDate: '2026-11-01', completedAt: '2026-11-01T12:00:00',
      closedAt: '2026-11-01T16:00:00', reporterName: null, technicianName: 'Volkan Sarı',
      findings: 'Yağ seviyesi düşük', actionsTaken: 'Yağ eklendi', noPartsUsed: true, parts: [] },
  ],
};

describe('EquipmentDetailPage (UC-4, FR-5, FR-28, FR-31)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    equipmentApi.getEquipmentDetail.mockResolvedValue(detail);
  });

  it('shows the equipment data, automatic status and repeated-failure warning', async () => {
    renderApp('/equipment/1', operator);

    expect(await screen.findByRole('heading', { name: /CNC-01/ })).toBeInTheDocument();
    expect(equipmentApi.getEquipmentDetail).toHaveBeenCalledWith('1');
    expect(screen.getByText(tr.equipmentStatus.OUT_OF_ORDER)).toBeInTheDocument();
    expect(screen.getByText('Mazak')).toBeInTheDocument();
    expect(screen.getByText('31.12.2026')).toBeInTheDocument();
    expect(screen.getByText(tr.equipment.repeatedFailureText(2, 90), { exact: false })).toBeInTheDocument();
    // operators cannot edit
    expect(screen.queryByRole('button', { name: tr.common.edit })).not.toBeInTheDocument();
  });

  it('lists open work orders with status, priority and technician', async () => {
    renderApp('/equipment/1', operator);

    const row = (await screen.findByText('Motor durdu')).closest('tr');
    expect(within(row).getByText(tr.workOrderStatus.IN_PROGRESS)).toBeInTheDocument();
    expect(within(row).getByText(tr.priorities.URGENT)).toBeInTheDocument();
    expect(within(row).getByText('Cem Yavuz')).toBeInTheDocument();
    expect(within(row).getByText('16.12.2026 08:30')).toBeInTheDocument();
  });

  it('shows the history of faults and planned maintenance with findings and parts', async () => {
    renderApp('/equipment/1', operator);

    expect(await screen.findByText('Rulman sesi')).toBeInTheDocument();
    expect(screen.getByText('Rulman aşınmış')).toBeInTheDocument();
    expect(screen.getByText('Rulman değiştirildi')).toBeInTheDocument();
    expect(screen.getByText('Rulman (6204) × 2 adet')).toBeInTheDocument();
    expect(screen.getByText('Yağ seviyesi düşük')).toBeInTheDocument();
    expect(screen.getByText(tr.equipment.noParts)).toBeInTheDocument();
    expect(screen.getAllByText(tr.equipment.plannedMaintenance).length).toBeGreaterThan(0);
  });

  it('supervisor sees the edit button', async () => {
    renderApp('/equipment/1', supervisor);
    expect(await screen.findByRole('button', { name: tr.common.edit })).toBeInTheDocument();
  });

  it('shows a Turkish message for unknown equipment', async () => {
    equipmentApi.getEquipmentDetail.mockRejectedValue(apiError(404, 'NOT_FOUND'));
    renderApp('/equipment/999', operator);

    expect(await screen.findByText(tr.errors.NOT_FOUND)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: tr.equipment.back })).toBeInTheDocument();
  });
});
