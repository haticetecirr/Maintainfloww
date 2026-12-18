import { tr } from '../../i18n/tr';
import { formatDateTime } from '../../utils/format';
import { auditValue } from './workOrderUtils';

// FR-32: who changed what and when, with old value, new value and reason. Read only (FR-33).
export default function AuditHistory({ history }) {
  if (history.length === 0) return <p className="muted">{tr.workOrders.noHistory}</p>;
  return (
    <ol className="timeline">
      {history.map((h) => (
        <li key={h.id}>
          <div>
            <strong>{tr.auditActions[h.action] ?? h.action}</strong>
            {(h.oldValue || h.newValue) && (
              <span>
                {': '}
                {h.oldValue && <>{auditValue(h.oldValue)} → </>}
                {auditValue(h.newValue)}
              </span>
            )}
          </div>
          <div className="muted">
            {h.userName ?? tr.workOrders.system}
            {h.userRole && ` (${tr.roles[h.userRole]})`} · {formatDateTime(h.timestamp)}
          </div>
          {h.reason && <div className="timeline-reason">{tr.faults.reason}: {h.reason}</div>}
        </li>
      ))}
    </ol>
  );
}
