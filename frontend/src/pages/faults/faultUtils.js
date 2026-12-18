// Small helpers shared by the fault pages (module 3).

export const IMPACTS = ['NO_IMPACT', 'SLOWED', 'STOPPED'];
export const PRIORITIES = ['URGENT', 'HIGH', 'MEDIUM', 'LOW'];
export const ACTIVE_STATUSES = ['ASSIGNED', 'IN_PROGRESS', 'ON_HOLD'];

export const MAX_PHOTO_BYTES = 5 * 1024 * 1024;

/** Quick check in the browser (FR-8); the server checks the file content again (NFR-5). */
export function isValidPhoto(file) {
  if (!file) return true;
  return ['image/jpeg', 'image/png'].includes(file.type) && file.size > 0 && file.size <= MAX_PHOTO_BYTES;
}

/** Equipment search by part of the code or name, e.g. "cnc 1" or "pres" (NFR-8). */
export function matchesEquipment(equipment, text) {
  const words = text.trim().toLocaleLowerCase('tr').split(/\s+/).filter(Boolean);
  const haystack = `${equipment.code} ${equipment.name}`.toLocaleLowerCase('tr');
  return words.every((w) => haystack.includes(w));
}

/** A reason is required for everything except changing the priority of a new (Open) report. */
export function needsReason(action, status) {
  if (action === 'priority') return status !== 'OPEN';
  if (action === 'assign') return status !== 'OPEN';
  return true;
}
