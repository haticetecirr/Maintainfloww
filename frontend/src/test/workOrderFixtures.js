// Shared test data of the module 4 (work order lifecycle) pages.
import { detailOf, fault } from './faultFixtures';

export function workOrder(overrides = {}) {
  return fault({
    id: 31, title: 'Bant motoru ısınıyor', status: 'ASSIGNED', priority: 'HIGH', impact: 'SLOWED',
    equipmentCode: 'KNV-02', equipmentName: 'Konveyör Hattı 2', equipmentLocation: 'Montaj Holü',
    technicianId: 3, technicianName: 'Cem Yavuz', version: 2, ...overrides,
  });
}

export function emptyRecord(overrides = {}) {
  return {
    findings: null, actionsTaken: null, completionNote: null, noPartsUsed: false, parts: [],
    completedAt: null, closedAt: null, ...overrides,
  };
}

export function detail(wo, recordOverrides = {}, overrides = {}) {
  return detailOf(wo, { description: 'Motor gövdesi çok sıcak', workRecord: emptyRecord(recordOverrides), ...overrides });
}

export const history = [
  { id: 1, action: 'CREATED', timestamp: '2026-12-18T08:30:00', userName: 'Ahmet Yılmaz', userRole: 'OPERATOR',
    oldValue: null, newValue: 'OPEN', reason: null },
  { id: 2, action: 'ASSIGNED', timestamp: '2026-12-18T08:40:00', userName: 'Serkan Uçar', userRole: 'SUPERVISOR',
    oldValue: null, newValue: 'Cem Yavuz', reason: null },
];
