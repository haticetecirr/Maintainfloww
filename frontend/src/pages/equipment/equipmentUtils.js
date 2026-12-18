// Small helpers shared by the equipment pages.

export const CATEGORIES = ['CNC', 'PRESS', 'WELDING_ROBOT', 'COMPRESSOR', 'CONVEYOR', 'AUXILIARY'];
export const STATUSES = ['RUNNING', 'UNDER_MAINTENANCE', 'OUT_OF_ORDER'];
export const CRITICALITIES = ['NORMAL', 'CRITICAL'];

/** True when a "yyyy-MM-dd" date is before today (overdue maintenance is shown in red, FR-24). */
export function isPastDate(value, today = new Date()) {
  if (!value) return false;
  const [y, m, d] = value.split('-').map(Number);
  const date = new Date(y, m - 1, d);
  const start = new Date(today.getFullYear(), today.getMonth(), today.getDate());
  return date < start;
}
