import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { errorMessage } from '../../api/errors';
import { changeStatus, getHistory, getWorkOrder, getWorkOrderPhoto } from '../../api/workOrders';
import { useAuth } from '../../auth/AuthContext';
import { tr } from '../../i18n/tr';
import { formatDate, formatDateTime } from '../../utils/format';
import Alert from '../../components/Alert';
import Badge from '../../components/Badge';
import ConfirmDialog from '../../components/ConfirmDialog';
import PriorityBadge from '../../components/PriorityBadge';
import WorkOrderStatusBadge from '../../components/WorkOrderStatusBadge';
import AuditHistory from './AuditHistory';
import ReasonDialog from './ReasonDialog';
import WorkRecordForm from './WorkRecordForm';
import WorkRecordView from './WorkRecordView';
import { REASON_ACTIONS, availableActions, canEditRecord, lastReopen } from './workOrderUtils';

const DONE_MESSAGES = {
  start: tr.workOrders.started,
  hold: tr.workOrders.held,
  resume: tr.workOrders.resumed,
  complete: tr.workOrders.completed,
  close: tr.workOrders.closed,
  sendBack: tr.workOrders.sentBack,
  reopen: tr.workOrders.reopened,
};

const REASON_HINTS = {
  hold: tr.workOrders.holdHint,
  sendBack: tr.workOrders.sendBackHint,
  reopen: tr.workOrders.reopenHint,
};

// UC-9, UC-10, UC-15: the work order page. Shows everything the technician needs (FR-19), the
// lifecycle buttons the user may press (FR-17, FR-18), the work record (FR-20, FR-21) and the
// audit history (FR-32). Buttons are large enough for work gloves (NFR-7).
export default function WorkOrderDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();
  const [detail, setDetail] = useState(null);
  const [history, setHistory] = useState([]);
  const [photoUrl, setPhotoUrl] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [dialog, setDialog] = useState(null); // 'close' | 'hold' | 'sendBack' | 'reopen'
  const [dialogError, setDialogError] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      const [d, h] = await Promise.all([getWorkOrder(id), getHistory(id)]);
      setDetail(d);
      setHistory(h);
    } catch (err) {
      setError(errorMessage(err));
    }
  }, [id]);

  useEffect(() => {
    load();
  }, [load]);

  // The photo endpoint needs the JWT, so it is loaded as a blob (NFR-5).
  useEffect(() => {
    if (!detail?.hasPhoto) return undefined;
    let url = '';
    getWorkOrderPhoto(id)
      .then((blob) => {
        url = URL.createObjectURL(blob);
        setPhotoUrl(url);
      })
      .catch(() => setPhotoUrl(''));
    return () => url && URL.revokeObjectURL(url);
  }, [id, detail?.hasPhoto]);

  const run = async (action, reason) => {
    setBusy(true);
    try {
      await changeStatus(id, action, { reason: reason ?? null, version: detail.workOrder.version });
      setDialog(null);
      setDialogError('');
      setError('');
      setSuccess(DONE_MESSAGES[action]);
      await load();
    } catch (err) {
      // A reason dialog stays open with the error; otherwise the error is shown on the page.
      if (REASON_ACTIONS.includes(action)) {
        setDialogError(errorMessage(err));
      } else {
        setDialog(null);
        setError(errorMessage(err));
      }
    } finally {
      setBusy(false);
    }
  };

  const press = (action) => {
    setSuccess('');
    setError('');
    setDialogError('');
    if (REASON_ACTIONS.includes(action) || action === 'close') setDialog(action);
    else run(action);
  };

  if (!detail) {
    return (
      <section>
        <Alert>{error}</Alert>
        {!error && <p>{tr.common.loading}</p>}
      </section>
    );
  }

  const wo = detail.workOrder;
  const editable = canEditRecord(user, wo);
  // "İşi tamamla" is part of the work record form, so it is not repeated in the action bar.
  const actions = availableActions(user, wo).filter((a) => a !== 'complete');
  const reopen = wo.reopenCount > 0 ? lastReopen(history) : null;

  return (
    <section>
      <div className="page-header">
        <h1>{tr.workOrders.detailTitle(wo.id)}</h1>
        <button type="button" className="btn btn-small btn-secondary" onClick={() => navigate(-1)}>
          {tr.workOrders.back}
        </button>
      </div>

      <Alert>{error}</Alert>
      <Alert type="success">{success}</Alert>

      <div className="card">
        <h2>{wo.type === 'FAULT' ? wo.title : tr.workOrderTypes.PLANNED}</h2>
        <div className="badge-row">
          <WorkOrderStatusBadge status={wo.status} overdue={wo.overdue} />
          <PriorityBadge priority={wo.priority} />
          <Badge tone="gray">{tr.workOrderTypes[wo.type]}</Badge>
          {wo.safetyRisk && <Badge tone="red">{tr.faults.safetyRiskBadge}</Badge>}
          {wo.reopenCount > 0 && <Badge tone="orange">{tr.faults.reopened(wo.reopenCount)}</Badge>}
        </div>

        {reopen && (
          <div className="alert alert-warning">
            {tr.workOrders.reopenedBanner(wo.reopenCount)}{' '}
            {tr.workOrders.reopenedBy(reopen.userName, formatDateTime(reopen.timestamp), reopen.reason)}
          </div>
        )}

        {actions.length > 0 && (
          <div className="action-bar">
            {actions.map((a) => (
              <button key={a} type="button" disabled={busy} onClick={() => press(a)}
                      className={`btn ${a === 'start' || a === 'resume' || a === 'close' ? 'btn-primary' : 'btn-secondary'}`}>
                {tr.workOrders[a]}
              </button>
            ))}
          </div>
        )}

        <dl className="details">
          <dt>{tr.faults.equipment}</dt>
          <dd><Link to={`/equipment/${wo.equipmentId}`}>{wo.equipmentCode}</Link> – {wo.equipmentName}</dd>
          <dt>{tr.faults.location}</dt>
          <dd>{wo.equipmentLocation}</dd>
          {detail.description && (
            <>
              <dt>{tr.faults.description}</dt>
              <dd>{detail.description}</dd>
            </>
          )}
          {wo.impact && (
            <>
              <dt>{tr.faults.impact}</dt>
              <dd>{tr.impacts[wo.impact]}</dd>
            </>
          )}
          {wo.reporterName && (
            <>
              <dt>{tr.faults.reporter}</dt>
              <dd>{wo.reporterName} · {formatDateTime(wo.createdAt)}</dd>
            </>
          )}
          {wo.plannedDate && (
            <>
              <dt>{tr.workOrders.plannedDate}</dt>
              <dd>{formatDate(wo.plannedDate)}</dd>
            </>
          )}
          <dt>{tr.faults.technician}</dt>
          <dd>{wo.technicianName ?? tr.faults.notAssigned}</dd>
          <dt>{tr.faults.targetDate}</dt>
          <dd>{formatDateTime(wo.targetDate)}</dd>
        </dl>
        {photoUrl && <img className="fault-photo" src={photoUrl} alt={tr.faults.photoAlt} />}
      </div>

      {editable ? (
        <WorkRecordForm key={`${wo.id}-${wo.status}`} workOrder={wo} workRecord={detail.workRecord}
                        onSaved={(d) => setDetail(d)}
                        onCompleted={() => { setSuccess(DONE_MESSAGES.complete); load(); }} />
      ) : (
        <WorkRecordView workRecord={detail.workRecord} />
      )}

      <div className="card">
        <h2>{tr.workOrders.history}</h2>
        <AuditHistory history={history} />
      </div>

      <div className="card">
        <h2>{tr.faults.recent}</h2>
        {detail.recentOnEquipment.length === 0 ? (
          <p className="muted">{tr.faults.noRecent}</p>
        ) : (
          <ul className="compact-list">
            {detail.recentOnEquipment.map((r) => (
              <li key={r.id}>
                <Link to={`/work-orders/${r.id}`}><strong>#{r.id}</strong></Link>{' '}
                {r.type === 'FAULT' ? r.title : tr.workOrderTypes.PLANNED}{' '}
                <WorkOrderStatusBadge status={r.status} />{' '}
                <span className="muted">{formatDateTime(r.createdAt)}</span>
              </li>
            ))}
          </ul>
        )}
      </div>

      {dialog === 'close' && (
        <ConfirmDialog title={tr.workOrders.close} message={tr.workOrders.closeConfirm}
                       confirmLabel={tr.workOrders.close} busy={busy}
                       onConfirm={() => run('close')} onCancel={() => setDialog(null)} />
      )}
      {REASON_ACTIONS.includes(dialog) && (
        <ReasonDialog title={`${tr.workOrders[dialog]} – #${wo.id}`} hint={REASON_HINTS[dialog]}
                      confirmLabel={tr.workOrders[dialog]} error={dialogError} busy={busy}
                      onConfirm={(reason) => run(dialog, reason)} onClose={() => setDialog(null)} />
      )}
    </section>
  );
}
