import { tr } from '../../i18n/tr';

// Rules of the work order page (module 4). The server checks them again; these only decide which
// buttons are shown (SRS Section 4, FR-17).

export const ACTIVE_STATUSES = ['ASSIGNED', 'IN_PROGRESS', 'ON_HOLD'];
export const DONE_STATUSES = ['COMPLETED', 'CLOSED'];

/** Actions that need a reason (FR-17, FR-18). */
export const REASON_ACTIONS = ['hold', 'sendBack', 'reopen'];

function isAssignedTechnician(user, wo) {
  return user?.role === 'TECHNICIAN' && wo?.technicianId === user.id;
}

/**
 * The lifecycle buttons a user sees for a work order (FR-17 table):
 * technician (own work order): start, hold, resume, complete; supervisor: hold, close, sendBack, reopen.
 */
export function availableActions(user, wo) {
  if (!user || !wo) return [];
  const own = isAssignedTechnician(user, wo);
  const supervisor = user.role === 'SUPERVISOR';
  const actions = [];
  if (wo.status === 'ASSIGNED' && own) actions.push('start');
  if (wo.status === 'IN_PROGRESS' && own) actions.push('complete');
  if (wo.status === 'IN_PROGRESS' && (own || supervisor)) actions.push('hold');
  if (wo.status === 'ON_HOLD' && own) actions.push('resume');
  if (wo.status === 'COMPLETED' && supervisor) actions.push('close', 'sendBack');
  if (wo.status === 'CLOSED' && supervisor) actions.push('reopen');
  return actions;
}

/** FR-20: the assigned technician edits the work record at any time before completion. */
export function canEditRecord(user, wo) {
  return isAssignedTechnician(user, wo) && ACTIVE_STATUSES.includes(wo.status);
}

export function emptyPart() {
  return { name: '', code: '', quantity: '', unit: 'adet' };
}

function isPartValid(p) {
  const quantity = Number(String(p.quantity).replace(',', '.'));
  return p.name.trim() !== '' && p.unit.trim() !== '' && Number.isFinite(quantity) && quantity > 0;
}

/**
 * Checks the work record in the browser. With forCompletion the FR-21 rule is checked too:
 * findings, actions and note filled, and at least one part or "No parts used".
 * Returns { field: 'Turkish message' }; empty object means valid.
 */
export function validateRecord(record, forCompletion) {
  const errors = {};
  if (record.parts.some((p) => !isPartValid(p))) errors.parts = tr.workOrders.partInvalid;
  if (!forCompletion) return errors;
  for (const field of ['findings', 'actionsTaken', 'completionNote']) {
    if (!record[field]?.trim()) errors[field] = tr.workOrders.required;
  }
  if (!errors.parts && record.parts.length === 0 && !record.noPartsUsed) {
    errors.parts = tr.workOrders.partsRequired;
  }
  return errors;
}

/** The request body of PUT /work-record (quantities as numbers, "," accepted as decimal separator). */
export function toRecordRequest(record, version) {
  return {
    findings: record.findings,
    actionsTaken: record.actionsTaken,
    completionNote: record.completionNote,
    noPartsUsed: record.noPartsUsed,
    parts: record.parts.map((p) => ({
      name: p.name.trim(),
      code: p.code.trim(),
      quantity: Number(String(p.quantity).replace(',', '.')),
      unit: p.unit.trim(),
    })),
    version,
  };
}

/** The form state from the work record of the API. */
export function recordFromDetail(workRecord) {
  return {
    findings: workRecord?.findings ?? '',
    actionsTaken: workRecord?.actionsTaken ?? '',
    completionNote: workRecord?.completionNote ?? '',
    noPartsUsed: workRecord?.noPartsUsed ?? false,
    parts: (workRecord?.parts ?? []).map((p) => ({
      name: p.name, code: p.code ?? '', quantity: String(p.quantity), unit: p.unit,
    })),
  };
}

/** Audit values are stored as names (IN_PROGRESS, URGENT) or text (technician name); shown in Turkish. */
export function auditValue(value) {
  if (value === null || value === undefined) return '';
  return tr.workOrderStatus[value] ?? tr.priorities[value] ?? value;
}

/** The latest reopen record, for "who reopened it, when and why" (FR-18). */
export function lastReopen(history) {
  return [...history].reverse().find((h) => h.action === 'REOPENED') ?? null;
}
