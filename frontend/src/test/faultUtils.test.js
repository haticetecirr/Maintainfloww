import { describe, expect, it } from 'vitest';
import { isValidPhoto, matchesEquipment, MAX_PHOTO_BYTES, needsReason } from '../pages/faults/faultUtils';

const file = (type, size) => ({ type, size });

describe('faultUtils', () => {
  it('accepts only JPEG or PNG up to 5 MB; no photo is fine (FR-8)', () => {
    expect(isValidPhoto(null)).toBe(true);
    expect(isValidPhoto(file('image/jpeg', 1000))).toBe(true);
    expect(isValidPhoto(file('image/png', MAX_PHOTO_BYTES))).toBe(true);
    expect(isValidPhoto(file('image/png', MAX_PHOTO_BYTES + 1))).toBe(false);
    expect(isValidPhoto(file('image/gif', 1000))).toBe(false);
    expect(isValidPhoto(file('application/pdf', 1000))).toBe(false);
  });

  it('finds equipment by part of the code or name, Turkish letters included (NFR-8)', () => {
    const e = { code: 'KMP-02', name: 'Vidalı Kompresör 2' };
    expect(matchesEquipment(e, 'kmp')).toBe(true);
    expect(matchesEquipment(e, 'kompresör 2')).toBe(true);
    expect(matchesEquipment(e, 'VİDALI')).toBe(true);
    expect(matchesEquipment(e, 'pres')).toBe(true);
    expect(matchesEquipment(e, 'cnc')).toBe(false);
  });

  it('needs a reason except on the first review of an Open report (FR-15, FR-16)', () => {
    expect(needsReason('priority', 'OPEN')).toBe(false);
    expect(needsReason('priority', 'ASSIGNED')).toBe(true);
    expect(needsReason('assign', 'OPEN')).toBe(false);
    expect(needsReason('assign', 'IN_PROGRESS')).toBe(true);
    expect(needsReason('reject', 'OPEN')).toBe(true);
  });
});
