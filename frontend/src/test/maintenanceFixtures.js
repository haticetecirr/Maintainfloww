// Shared test data of the module 5 (planned maintenance, notifications, dashboard) pages.
import { fault } from './faultFixtures';

export function planned(overrides = {}) {
  return fault({
    id: 41, type: 'PLANNED', title: null, status: 'ASSIGNED', priority: 'MEDIUM', impact: null,
    equipmentId: 25, equipmentCode: 'KRB-05', equipmentName: 'Kaynak Robotu 5', equipmentLocation: 'Kaynak Hattı',
    reporterId: null, reporterName: null, technicianId: 5, technicianName: 'Volkan Sarı',
    plannedDate: '2026-12-15', targetDate: '2026-12-15T23:59:00', overdue: true, version: 3, ...overrides,
  });
}

export function postponed(overrides = {}, woOverrides = {}) {
  const wo = planned(woOverrides);
  return {
    workOrder: wo, originalPlannedDate: wo.plannedDate, plannedDate: wo.plannedDate, daysLate: 3,
    interruptedById: null, interruptedByTitle: null, ...overrides,
  };
}

export function notification(overrides = {}) {
  return {
    id: 1, type: 'NEW_FAULT', message: 'Work order #21 (PRS-01): new fault reported', urgent: true, read: false,
    createdAt: '2026-12-18T08:30:00', workOrderId: 21, workOrderType: 'FAULT', title: 'Koç inmiyor',
    priority: 'URGENT', equipmentCode: 'PRS-01', equipmentName: 'Hidrolik Pres 1', ...overrides,
  };
}

export function dashboardData(overrides = {}) {
  return {
    openWorkOrders: 18,
    overdueWorkOrders: 2,
    outOfOrderEquipment: [{ id: 2, code: 'PRS-01', name: 'Hidrolik Pres 1', location: 'Pres Holü', criticality: 'CRITICAL' }],
    repeatedFailures: [{ id: 7, code: 'CNC-07', name: 'CNC Torna 7', faultCount90Days: 3 }],
    plannedDueNext7Days: [planned({ id: 42, equipmentCode: 'CNC-08', status: 'OPEN', overdue: false, plannedDate: '2026-12-21' })],
    overduePlanned: [planned()],
    reopened: [fault({ id: 33, title: 'Kompresör basınç yapmıyor', status: 'ASSIGNED', reopenCount: 1 })],
    onHold: [],
    technicianWorkload: [
      { technicianId: 3, fullName: 'Cem Yavuz', specialty: 'MECHANICAL', openWorkOrders: 3 },
      { technicianId: 8, fullName: 'Selin Kaplan', specialty: 'ELECTRICAL', openWorkOrders: 0 },
    ],
    generatedAt: '2026-12-18T09:30:00',
    ...overrides,
  };
}
