import { describe, expect, it } from 'vitest';
import { tr } from '../i18n/tr';
import {
  auditValue, availableActions, canEditRecord, emptyPart, lastReopen, toRecordRequest, validateRecord,
} from '../pages/workorders/workOrderUtils';

const tech = { id: 3, role: 'TECHNICIAN' };
const otherTech = { id: 5, role: 'TECHNICIAN' };
const supervisor = { id: 1, role: 'SUPERVISOR' };
const operator = { id: 9, role: 'OPERATOR' };
const wo = (status) => ({ status, technicianId: 3 });

describe('workOrderUtils (FR-17, FR-20, FR-21)', () => {
  it('shows only the actions of the FR-17 table to the right person', () => {
    expect(availableActions(tech, wo('ASSIGNED'))).toEqual(['start']);
    expect(availableActions(tech, wo('IN_PROGRESS'))).toEqual(['complete', 'hold']);
    expect(availableActions(tech, wo('ON_HOLD'))).toEqual(['resume']);
    expect(availableActions(tech, wo('COMPLETED'))).toEqual([]);
    expect(availableActions(supervisor, wo('IN_PROGRESS'))).toEqual(['hold']);
    expect(availableActions(supervisor, wo('COMPLETED'))).toEqual(['close', 'sendBack']);
    expect(availableActions(supervisor, wo('CLOSED'))).toEqual(['reopen']);
    expect(availableActions(supervisor, wo('REJECTED'))).toEqual([]);
    expect(availableActions(otherTech, wo('ASSIGNED'))).toEqual([]);
    expect(availableActions(operator, wo('IN_PROGRESS'))).toEqual([]);
  });

  it('only the assigned technician edits the record, before completion', () => {
    expect(canEditRecord(tech, wo('ON_HOLD'))).toBe(true);
    expect(canEditRecord(tech, wo('COMPLETED'))).toBe(false);
    expect(canEditRecord(otherTech, wo('IN_PROGRESS'))).toBe(false);
    expect(canEditRecord(supervisor, wo('IN_PROGRESS'))).toBe(false);
  });

  it('checks the completion rule only when completing (FR-21)', () => {
    const empty = { findings: '', actionsTaken: '', completionNote: '', noPartsUsed: false, parts: [] };
    expect(validateRecord(empty, false)).toEqual({});
    expect(Object.keys(validateRecord(empty, true))).toEqual(['findings', 'actionsTaken', 'completionNote', 'parts']);
    const filled = { findings: 'a', actionsTaken: 'b', completionNote: 'c', noPartsUsed: true, parts: [] };
    expect(validateRecord(filled, true)).toEqual({});
  });

  it('refuses a part without name or with zero quantity', () => {
    const record = { findings: 'a', actionsTaken: 'b', completionNote: 'c', noPartsUsed: false,
      parts: [{ ...emptyPart(), name: 'Kayış', quantity: '0' }] };
    expect(validateRecord(record, false).parts).toBe(tr.workOrders.partInvalid);
  });

  it('sends quantities as numbers and accepts a comma', () => {
    const body = toRecordRequest({ findings: 'a', actionsTaken: '', completionNote: '', noPartsUsed: false,
      parts: [{ name: ' Gres ', code: ' ', quantity: '0,25', unit: 'kg ' }] }, 7);
    expect(body.parts).toEqual([{ name: 'Gres', code: '', quantity: 0.25, unit: 'kg' }]);
    expect(body.version).toBe(7);
  });

  it('shows audit values in Turkish and finds the last reopen', () => {
    expect(auditValue('IN_PROGRESS')).toBe('Devam ediyor');
    expect(auditValue('URGENT')).toBe('Acil');
    expect(auditValue('Cem Yavuz')).toBe('Cem Yavuz');
    expect(auditValue(null)).toBe('');
    const history = [{ action: 'REOPENED', reason: 'ilk' }, { action: 'STATUS_CHANGED' }, { action: 'REOPENED', reason: 'son' }];
    expect(lastReopen(history).reason).toBe('son');
    expect(lastReopen([])).toBeNull();
  });
});
