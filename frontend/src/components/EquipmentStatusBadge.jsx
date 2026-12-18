import { tr } from '../i18n/tr';
import Badge from './Badge';

// Equipment status with color and text (FR-28, NFR-10).
const TONES = { RUNNING: 'green', UNDER_MAINTENANCE: 'orange', OUT_OF_ORDER: 'red' };

export default function EquipmentStatusBadge({ status }) {
  return <Badge tone={TONES[status] ?? 'gray'}>{tr.equipmentStatus[status] ?? status}</Badge>;
}
