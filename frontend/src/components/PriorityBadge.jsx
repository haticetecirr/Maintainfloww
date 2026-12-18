import { tr } from '../i18n/tr';
import Badge from './Badge';

// Work order priority with color and text (FR-12, NFR-10).
export const PRIORITY_TONES = { URGENT: 'red', HIGH: 'orange', MEDIUM: 'blue', LOW: 'gray' };

export default function PriorityBadge({ priority }) {
  if (!priority) return null;
  return <Badge tone={PRIORITY_TONES[priority] ?? 'gray'}>{tr.priorities[priority] ?? priority}</Badge>;
}
