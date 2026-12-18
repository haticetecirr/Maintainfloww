import { tr } from '../i18n/tr';
import Badge from './Badge';

// Work order status with color and text (FR-17, NFR-10). Overdue is shown in red with text (FR-24).
export const STATUS_TONES = {
  OPEN: 'blue', ASSIGNED: 'blue', IN_PROGRESS: 'orange', ON_HOLD: 'orange',
  COMPLETED: 'green', CLOSED: 'gray', REJECTED: 'gray',
};

export default function WorkOrderStatusBadge({ status, overdue }) {
  return (
    <>
      <Badge tone={STATUS_TONES[status] ?? 'gray'}>{tr.workOrderStatus[status] ?? status}</Badge>
      {overdue && <> <Badge tone="red">{tr.faults.overdue}</Badge></>}
    </>
  );
}
