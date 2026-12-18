import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getEquipmentDetail } from '../../api/equipment';
import { errorMessage } from '../../api/errors';
import { useAuth } from '../../auth/AuthContext';
import { tr } from '../../i18n/tr';
import { formatDate, formatDateTime } from '../../utils/format';
import Alert from '../../components/Alert';
import Badge from '../../components/Badge';
import EquipmentStatusBadge from '../../components/EquipmentStatusBadge';
import EquipmentFormDialog from './EquipmentFormDialog';
import { isPastDate } from './equipmentUtils';

const STATUS_TONES = {
  OPEN: 'blue', ASSIGNED: 'blue', IN_PROGRESS: 'orange', ON_HOLD: 'orange',
  COMPLETED: 'green', CLOSED: 'gray', REJECTED: 'gray',
};
const PRIORITY_TONES = { URGENT: 'red', HIGH: 'orange', MEDIUM: 'blue', LOW: 'gray' };

function WorkOrderTitle({ wo }) {
  return (
    <span>
      <strong>#{wo.id}</strong> {wo.type === 'FAULT' ? wo.title : tr.equipment.plannedMaintenance}{' '}
      <Badge tone={wo.type === 'FAULT' ? 'red' : 'blue'}>{tr.workOrderTypes[wo.type]}</Badge>
    </span>
  );
}

// Open work orders of the machine (FR-5).
function OpenWorkOrders({ items }) {
  if (items.length === 0) return <p className="muted">{tr.equipment.noOpenWorkOrders}</p>;
  return (
    <div className="table-wrapper">
      <table className="table">
        <thead>
          <tr>
            <th>{tr.equipment.workOrder}</th>
            <th>{tr.equipment.status}</th>
            <th>{tr.equipment.createdAt}</th>
            <th>{tr.equipment.technician}</th>
          </tr>
        </thead>
        <tbody>
          {items.map((wo) => (
            <tr key={wo.id}>
              <td data-label={tr.equipment.workOrder}><WorkOrderTitle wo={wo} /></td>
              <td data-label={tr.equipment.status}>
                <Badge tone={STATUS_TONES[wo.status]}>{tr.workOrderStatus[wo.status]}</Badge>{' '}
                {wo.priority && <Badge tone={PRIORITY_TONES[wo.priority]}>{tr.priorities[wo.priority]}</Badge>}
              </td>
              <td data-label={tr.equipment.createdAt}>
                {wo.type === 'PLANNED' ? formatDate(wo.plannedDate) : formatDateTime(wo.createdAt)}
              </td>
              <td data-label={tr.equipment.technician}>{wo.technicianName ?? '—'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

// History of finished work orders with findings and parts (FR-5).
function History({ items }) {
  if (items.length === 0) return <p className="muted">{tr.equipment.noHistory}</p>;
  return (
    <ol className="history-list">
      {items.map((wo) => (
        <li key={wo.id} className="card history-item">
          <div className="history-head">
            <WorkOrderTitle wo={wo} />
            <Badge tone={STATUS_TONES[wo.status]}>{tr.workOrderStatus[wo.status]}</Badge>
          </div>
          <dl className="details">
            <dt>{tr.equipment.createdAt}</dt>
            <dd>{formatDateTime(wo.createdAt)}</dd>
            {wo.impact && (
              <>
                <dt>{tr.equipment.impact}</dt>
                <dd>{tr.impacts[wo.impact]}</dd>
              </>
            )}
            {wo.reporterName && (
              <>
                <dt>{tr.equipment.reportedBy}</dt>
                <dd>{wo.reporterName}</dd>
              </>
            )}
            <dt>{tr.equipment.technician}</dt>
            <dd>{wo.technicianName ?? '—'}</dd>
            {wo.closedAt && (
              <>
                <dt>{tr.equipment.closedAt}</dt>
                <dd>{formatDateTime(wo.closedAt)}</dd>
              </>
            )}
            {wo.findings && (
              <>
                <dt>{tr.equipment.findings}</dt>
                <dd>{wo.findings}</dd>
              </>
            )}
            {wo.actionsTaken && (
              <>
                <dt>{tr.equipment.actionsTaken}</dt>
                <dd>{wo.actionsTaken}</dd>
              </>
            )}
            {(wo.parts.length > 0 || wo.noPartsUsed) && (
              <>
                <dt>{tr.equipment.parts}</dt>
                <dd>
                  {wo.parts.length === 0
                    ? tr.equipment.noParts
                    : wo.parts.map((p) => `${p.name}${p.code ? ` (${p.code})` : ''} × ${p.quantity} ${p.unit}`).join(', ')}
                </dd>
              </>
            )}
          </dl>
        </li>
      ))}
    </ol>
  );
}

// UC-4: equipment detail page with status, open work orders and history (FR-5).
export default function EquipmentDetailPage() {
  const { id } = useParams();
  const { hasRole } = useAuth();
  const [detail, setDetail] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [editing, setEditing] = useState(false);

  const load = useCallback(async () => {
    try {
      setDetail(await getEquipmentDetail(id));
      setError('');
    } catch (err) {
      setError(errorMessage(err));
    }
  }, [id]);

  useEffect(() => {
    load();
  }, [load]);

  if (!detail) {
    return (
      <section>
        <Alert>{error}</Alert>
        {!error && <p>{tr.common.loading}</p>}
        <Link to="/equipment">{tr.equipment.back}</Link>
      </section>
    );
  }

  const e = detail.equipment;
  const field = (label, value) => (
    <>
      <dt>{label}</dt>
      <dd>{value || '—'}</dd>
    </>
  );

  return (
    <section>
      <Link to="/equipment">← {tr.equipment.back}</Link>
      <div className="page-header">
        <h1>
          {e.code} – {e.name}
        </h1>
        {hasRole('SUPERVISOR') && e.active && (
          <button type="button" className="btn btn-primary" onClick={() => setEditing(true)}>
            {tr.common.edit}
          </button>
        )}
      </div>

      <Alert>{error}</Alert>
      <Alert type="success">{success}</Alert>

      <div className="badge-row">
        <EquipmentStatusBadge status={e.status} />
        <Badge tone={e.criticality === 'CRITICAL' ? 'blue' : 'gray'}>{tr.criticality[e.criticality]}</Badge>
        {!e.active && <Badge>{tr.equipment.inactive}</Badge>}
        <span className="muted">{tr.equipment.faultCount(e.faultCount90Days)}</span>
      </div>

      {e.repeatedFailure && (
        <div className="alert alert-error" role="status">
          <strong>{tr.equipment.repeatedFailure}:</strong> {tr.equipment.repeatedFailureText(e.faultCount90Days, 90)}
        </div>
      )}

      <div className="card">
        <h2>{tr.equipment.details}</h2>
        <dl className="details">
          {field(tr.equipment.category, tr.categories[e.category])}
          {field(tr.equipment.location, e.location)}
          {field(tr.equipment.brand, e.brand)}
          {field(tr.equipment.model, e.model)}
          {field(tr.equipment.serialNumber, e.serialNumber)}
          {field(tr.equipment.interval, e.maintenanceIntervalDays)}
          {field(tr.equipment.lastMaintenance, formatDate(e.lastMaintenanceDate))}
          <dt>{tr.equipment.nextMaintenance}</dt>
          <dd>
            {formatDate(e.nextMaintenanceDate) || '—'}{' '}
            {e.active && isPastDate(e.nextMaintenanceDate) && <Badge tone="red">{tr.equipment.overdue}</Badge>}
          </dd>
        </dl>
      </div>

      <h2 className="section-title">{tr.equipment.openWorkOrders}</h2>
      <OpenWorkOrders items={detail.openWorkOrders} />

      <h2 className="section-title">{tr.equipment.history}</h2>
      <History items={detail.history} />

      {editing && (
        <EquipmentFormDialog
          equipment={e}
          onClose={() => setEditing(false)}
          onSaved={() => {
            setEditing(false);
            setSuccess(tr.equipment.updated);
            load();
          }}
        />
      )}
    </section>
  );
}
