import { describe, expect, it } from 'vitest';
import { formatDate, formatDateTime } from '../utils/format';
import { isPastDate } from '../pages/equipment/equipmentUtils';

describe('date helpers (NFR-9)', () => {
  it('shows a date-only value as dd.MM.yyyy without shifting the day', () => {
    expect(formatDate('2026-01-05')).toBe('05.01.2026');
  });

  it('shows date and time in 24-hour format', () => {
    expect(formatDateTime('2026-12-16T18:05:00')).toBe('16.12.2026 18:05');
  });

  it('isPastDate is true only for days before today', () => {
    const today = new Date(2026, 11, 17, 15, 0);
    expect(isPastDate('2026-12-16', today)).toBe(true);
    expect(isPastDate('2026-12-17', today)).toBe(false);
    expect(isPastDate('2026-12-18', today)).toBe(false);
    expect(isPastDate(null, today)).toBe(false);
  });
});
