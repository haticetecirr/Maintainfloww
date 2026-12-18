// Shared test data of the module 3 (fault) pages.

export const cnc = {
  id: 1, code: 'CNC-01', name: 'CNC Torna 1', category: 'CNC', location: 'Talaşlı İmalat Holü',
  criticality: 'CRITICAL', status: 'RUNNING', active: true,
};
export const press = {
  id: 2, code: 'PRS-01', name: 'Hidrolik Pres 1', category: 'PRESS', location: 'Pres Holü',
  criticality: 'NORMAL', status: 'RUNNING', active: true,
};

export function fault(overrides = {}) {
  return {
    id: 21, type: 'FAULT', title: 'Koç inmiyor', status: 'OPEN', priority: 'URGENT',
    createdAt: '2026-12-18T08:30:00', targetDate: '2026-12-19T08:30:00', overdue: false,
    equipmentId: 2, equipmentCode: 'PRS-01', equipmentName: 'Hidrolik Pres 1', equipmentLocation: 'Pres Holü',
    equipmentCriticality: 'NORMAL', impact: 'STOPPED', safetyRisk: false, reporterId: 9,
    reporterName: 'Ahmet Yılmaz', technicianId: null, technicianName: null, plannedDate: null,
    reopenCount: 0, version: 0, ...overrides,
  };
}

export function detailOf(wo, overrides = {}) {
  return {
    workOrder: wo, description: 'Hidrolik basınç düşük', hasPhoto: false, suggestedPriority: 'URGENT',
    comments: [], recentOnEquipment: [], ...overrides,
  };
}
