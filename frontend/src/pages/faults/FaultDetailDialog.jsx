import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { errorMessage } from '../../api/errors';
import { addComment, getWorkOrder, getWorkOrderPhoto } from '../../api/workOrders';
import { useAuth } from '../../auth/AuthContext';
import { tr } from '../../i18n/tr';
import { formatDateTime } from '../../utils/format';
import Alert from '../../components/Alert';
import Badge from '../../components/Badge';
import Modal from '../../components/Modal';
import PriorityBadge from '../../components/PriorityBadge';
import WorkOrderStatusBadge from '../../components/WorkOrderStatusBadge';

/** FR-10: the reporting operator (own report) and supervisors comment until Closed or Rejected. */
export function canComment(user, wo) {
  if (!user || !wo || wo.type !== 'FAULT') return false;
  if (wo.status === 'CLOSED' || wo.status === 'REJECTED') return false;
  if (user.role === 'SUPERVISOR') return true;
  return user.role === 'OPERATOR' && wo.reporterId === user.id;
}

// Full fault report: details, photo, comments and the last work orders on the machine (FR-8 to FR-12, FR-19).
export default function FaultDetailDialog({ id, onClose }) {
  const { user } = useAuth();
  const [detail, setDetail] = useState(null);
  const [photoUrl, setPhotoUrl] = useState('');
  const [error, setError] = useState('');
  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);

  useEffect(() => {
    let ignore = false;
    getWorkOrder(id)
      .then((data) => !ignore && setDetail(data))
      .catch((err) => !ignore && setError(errorMessage(err)));
    return () => {
      ignore = true;
    };
  }, [id]);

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

  const handleComment = async (e) => {
    e.preventDefault();
    if (!text.trim()) return;
    setSending(true);
    try {
      const comment = await addComment(id, text.trim());
      setDetail((d) => ({ ...d, comments: [...d.comments, comment] }));
      setText('');
      setError('');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSending(false);
    }
  };

  const wo = detail?.workOrder;

  return (
    <Modal title={tr.faults.detailTitle(id)} onClose={onClose}>
      <Alert>{error}</Alert>
      {!detail ? (
        !error && <p>{tr.common.loading}</p>
      ) : (
        <>
          <h3 className="section-title">{wo.title}</h3>
          <div className="badge-row">
            <WorkOrderStatusBadge status={wo.status} overdue={wo.overdue} />
            <PriorityBadge priority={wo.priority} />
            {wo.safetyRisk && <Badge tone="red">{tr.faults.safetyRiskBadge}</Badge>}
            {wo.reopenCount > 0 && <Badge tone="orange">{tr.faults.reopened(wo.reopenCount)}</Badge>}
          </div>
          <dl className="details">
            <dt>{tr.faults.equipment}</dt>
            <dd><Link to={`/equipment/${wo.equipmentId}`}>{wo.equipmentCode}</Link> – {wo.equipmentName}</dd>
            <dt>{tr.faults.location}</dt>
            <dd>{wo.equipmentLocation}</dd>
            <dt>{tr.faults.description}</dt>
            <dd>{detail.description}</dd>
            <dt>{tr.faults.impact}</dt>
            <dd>{tr.impacts[wo.impact]}</dd>
            <dt>{tr.faults.reporter}</dt>
            <dd>{wo.reporterName}</dd>
            <dt>{tr.faults.reportedAt}</dt>
            <dd>{formatDateTime(wo.createdAt)}</dd>
            <dt>{tr.faults.technician}</dt>
            <dd>{wo.technicianName ?? tr.faults.notAssigned}</dd>
            <dt>{tr.faults.targetDate}</dt>
            <dd>{formatDateTime(wo.targetDate)}</dd>
            {detail.suggestedPriority && (
              <>
                <dt>{tr.faults.suggested}</dt>
                <dd><PriorityBadge priority={detail.suggestedPriority} /></dd>
              </>
            )}
          </dl>
          {photoUrl && <img className="fault-photo" src={photoUrl} alt={tr.faults.photoAlt} />}

          <h3 className="section-title">{tr.faults.recent}</h3>
          {detail.recentOnEquipment.length === 0 ? (
            <p className="muted">{tr.faults.noRecent}</p>
          ) : (
            <ul className="compact-list">
              {detail.recentOnEquipment.map((r) => (
                <li key={r.id}>
                  <strong>#{r.id}</strong> {r.type === 'FAULT' ? r.title : tr.workOrderTypes.PLANNED}{' '}
                  <WorkOrderStatusBadge status={r.status} />{' '}
                  <span className="muted">{formatDateTime(r.createdAt)}</span>
                </li>
              ))}
            </ul>
          )}

          <h3 className="section-title">{tr.faults.comments}</h3>
          {detail.comments.length === 0 && <p className="muted">{tr.faults.noComments}</p>}
          {detail.comments.map((c) => (
            <div key={c.id} className="comment">
              <strong>{c.authorName}</strong>{' '}
              <span className="muted">{tr.roles[c.authorRole]} · {formatDateTime(c.createdAt)}</span>
              <p>{c.text}</p>
            </div>
          ))}
          {canComment(user, wo) && (
            <form onSubmit={handleComment} className="form-field">
              <label htmlFor="comment">{tr.faults.addComment}</label>
              <textarea id="comment" rows={2} maxLength={1000} placeholder={tr.faults.commentPlaceholder}
                        value={text} onChange={(e) => setText(e.target.value)} />
              <div className="form-actions">
                <button type="submit" className="btn btn-primary" disabled={sending || !text.trim()}>
                  {tr.faults.commentSend}
                </button>
              </div>
            </form>
          )}
        </>
      )}
      <div className="form-actions">
        {/* Module 4: full work order page with work record and status history (FR-20, FR-32). */}
        <Link to={`/work-orders/${id}`} className="btn btn-secondary">{tr.faults.openWorkOrderPage}</Link>
        <button type="button" className="btn btn-secondary" onClick={onClose}>{tr.common.close}</button>
      </div>
    </Modal>
  );
}
