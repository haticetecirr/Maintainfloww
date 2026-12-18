import { tr } from '../../i18n/tr';
import { formatDateTime } from '../../utils/format';

// The work record read only: for supervisors, operators and after completion (FR-20).
export default function WorkRecordView({ workRecord }) {
  const r = workRecord;
  const empty = !r || (!r.findings && !r.actionsTaken && !r.completionNote && r.parts.length === 0 && !r.noPartsUsed);
  return (
    <div className="card">
      <h2>{tr.workOrders.workRecord}</h2>
      {empty ? (
        <p className="muted">{tr.workOrders.emptyRecord}</p>
      ) : (
        <dl className="details">
          <dt>{tr.workOrders.findings}</dt>
          <dd>{r.findings}</dd>
          <dt>{tr.workOrders.actionsTaken}</dt>
          <dd>{r.actionsTaken}</dd>
          <dt>{tr.workOrders.parts}</dt>
          <dd>
            {r.parts.length > 0 ? (
              <ul className="compact-list">
                {r.parts.map((p) => (
                  <li key={p.id}>
                    {p.name}{p.code && ` (${p.code})`} – {p.quantity} {p.unit}
                  </li>
                ))}
              </ul>
            ) : (
              r.noPartsUsed ? tr.workOrders.noParts : <span className="muted">{tr.workOrders.noPartsListed}</span>
            )}
          </dd>
          <dt>{tr.workOrders.completionNote}</dt>
          <dd>{r.completionNote}</dd>
          {r.completedAt && (
            <>
              <dt>{tr.workOrders.completedAt}</dt>
              <dd>{formatDateTime(r.completedAt)}</dd>
            </>
          )}
          {r.closedAt && (
            <>
              <dt>{tr.workOrders.closedAt}</dt>
              <dd>{formatDateTime(r.closedAt)}</dd>
            </>
          )}
        </dl>
      )}
    </div>
  );
}
