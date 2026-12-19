// Small helpers of the planned maintenance page (module 5).

const pad = (n) => String(n).padStart(2, '0');

/** Today as yyyy-MM-dd in local time, the format of <input type="date">. */
export function todayIso(now = new Date()) {
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

/** True when the date was moved away from the original planned date (FR-27). */
export function isRescheduled(item) {
  return item.plannedDate !== item.originalPlannedDate;
}
