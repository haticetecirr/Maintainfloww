import { describe, expect, it } from 'vitest';
import { isRescheduled, todayIso } from '../pages/maintenance/maintenanceUtils';

describe('maintenanceUtils', () => {
  it('todayIso uses local time and pads month and day', () => {
    expect(todayIso(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05');
    expect(todayIso(new Date(2026, 11, 18, 0, 1))).toBe('2026-12-18');
  });

  it('isRescheduled is true only when the date moved (FR-27)', () => {
    expect(isRescheduled({ originalPlannedDate: '2026-12-15', plannedDate: '2026-12-15' })).toBe(false);
    expect(isRescheduled({ originalPlannedDate: '2026-12-15', plannedDate: '2026-12-22' })).toBe(true);
  });
});
