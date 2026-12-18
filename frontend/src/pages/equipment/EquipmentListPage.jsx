import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { deactivateEquipment, listEquipment } from '../../api/equipment';
import { errorMessage } from '../../api/errors';
import { useAuth } from '../../auth/AuthContext';
import { tr } from '../../i18n/tr';
import { formatDate } from '../../utils/format';
import Alert from '../../components/Alert';
import Badge from '../../components/Badge';
import ConfirmDialog from '../../components/ConfirmDialog';
import EquipmentStatusBadge from '../../components/EquipmentStatusBadge';
import EquipmentFormDialog from './EquipmentFormDialog';
import { CATEGORIES, STATUSES, isPastDate } from './equipmentUtils';

// UC-3 and UC-4: equipment list with search and filters (FR-6).
// Everyone can view; only the supervisor can add, edit or deactivate (FR-3, FR-4).
export default function EquipmentListPage() {
  const { hasRole } = useAuth();
  const isSupervisor = hasRole('SUPERVISOR');

  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [q, setQ] = useState('');
  const [category, setCategory] = useState('');
  const [status, setStatus] = useState('');
  const [showInactive, setShowInactive] = useState(false);
  // dialog: { type: 'form' | 'deactivate', equipment? }
  const [dialog, setDialog] = useState(null);
  const [busy, setBusy] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  // The server searches and filters (FR-6). A newer request wins over an older, slower one.
  useEffect(() => {
    let ignore = false;
    setLoading(true);
    listEquipment({ q: q.trim(), category, status, active: showInactive ? '' : true })
      .then((data) => {
        if (!ignore) {
          setItems(data);
          setError('');
        }
      })
      .catch((err) => !ignore && setError(errorMessage(err)))
      .finally(() => !ignore && setLoading(false));
    return () => {
      ignore = true;
    };
  }, [q, category, status, showInactive, reloadKey]);

  const closeDialog = () => setDialog(null);

  const handleSaved = (saved, isNew) => {
    setSuccess(isNew ? tr.equipment.created : tr.equipment.updated);
    setError('');
    closeDialog();
    setReloadKey((k) => k + 1);
    if (!isNew) setItems((list) => list.map((e) => (e.id === saved.id ? saved : e)));
  };

  const handleDeactivate = async () => {
    setBusy(true);
    try {
      await deactivateEquipment(dialog.equipment.id);
      setSuccess(tr.equipment.deactivated);
      setError('');
      setReloadKey((k) => k + 1);
    } catch (err) {
      setError(errorMessage(err));
      setSuccess('');
    } finally {
      setBusy(false);
      closeDialog();
    }
  };

  return (
    <section>
      <div className="page-header">
        <h1>{tr.equipment.title}</h1>
        {isSupervisor && (
          <button type="button" className="btn btn-primary" onClick={() => setDialog({ type: 'form' })}>
            {tr.equipment.add}
          </button>
        )}
      </div>

      <Alert>{error}</Alert>
      <Alert type="success">{success}</Alert>

      <div className="filters">
        <input
          type="search"
          placeholder={tr.equipment.search}
          aria-label={tr.equipment.search}
          value={q}
          onChange={(e) => setQ(e.target.value)}
        />
        <select aria-label={tr.equipment.category} value={category} onChange={(e) => setCategory(e.target.value)}>
          <option value="">{tr.equipment.allCategories}</option>
          {CATEGORIES.map((c) => (
            <option key={c} value={c}>{tr.categories[c]}</option>
          ))}
        </select>
        <select aria-label={tr.equipment.status} value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">{tr.equipment.allStatuses}</option>
          {STATUSES.map((s) => (
            <option key={s} value={s}>{tr.equipmentStatus[s]}</option>
          ))}
        </select>
        {isSupervisor && (
          <label className="checkbox">
            <input type="checkbox" checked={showInactive} onChange={(e) => setShowInactive(e.target.checked)} />
            {tr.equipment.showInactive}
          </label>
        )}
      </div>

      {loading && items.length === 0 ? (
        <p>{tr.common.loading}</p>
      ) : items.length === 0 ? (
        <p className="muted">{tr.equipment.empty}</p>
      ) : (
        <div className="table-wrapper">
          <table className="table">
            <thead>
              <tr>
                <th>{tr.equipment.code}</th>
                <th>{tr.equipment.name}</th>
                <th>{tr.equipment.category}</th>
                <th>{tr.equipment.location}</th>
                <th>{tr.equipment.status}</th>
                <th>{tr.equipment.nextMaintenance}</th>
                {isSupervisor && <th>{tr.common.actions}</th>}
              </tr>
            </thead>
            <tbody>
              {items.map((e) => (
                <tr key={e.id} className={e.active ? '' : 'row-inactive'}>
                  <td data-label={tr.equipment.code} className="nowrap">
                    <Link to={`/equipment/${e.id}`}><strong>{e.code}</strong></Link>
                  </td>
                  <td data-label={tr.equipment.name}>
                    {e.name}
                    <div className="badge-row">
                      {e.criticality === 'CRITICAL' && <Badge tone="blue">{tr.criticality.CRITICAL}</Badge>}
                      {e.repeatedFailure && <Badge tone="red">{tr.equipment.repeatedFailure}</Badge>}
                      {!e.active && <Badge>{tr.equipment.inactive}</Badge>}
                    </div>
                  </td>
                  <td data-label={tr.equipment.category}>{tr.categories[e.category]}</td>
                  <td data-label={tr.equipment.location}>{e.location}</td>
                  <td data-label={tr.equipment.status}><EquipmentStatusBadge status={e.status} /></td>
                  <td data-label={tr.equipment.nextMaintenance}>
                    {formatDate(e.nextMaintenanceDate)}{' '}
                    {e.active && isPastDate(e.nextMaintenanceDate) && <Badge tone="red">{tr.equipment.overdue}</Badge>}
                  </td>
                  {isSupervisor && (
                    <td data-label={tr.common.actions}>
                      {e.active && (
                        <div className="row-actions">
                          <button type="button" className="btn btn-small"
                                  onClick={() => setDialog({ type: 'form', equipment: e })}>
                            {tr.common.edit}
                          </button>
                          <button type="button" className="btn btn-small btn-danger"
                                  onClick={() => setDialog({ type: 'deactivate', equipment: e })}>
                            {tr.equipment.deactivate}
                          </button>
                        </div>
                      )}
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {dialog?.type === 'form' && (
        <EquipmentFormDialog equipment={dialog.equipment} onSaved={handleSaved} onClose={closeDialog} />
      )}
      {dialog?.type === 'deactivate' && (
        <ConfirmDialog
          title={tr.equipment.deactivate}
          message={tr.equipment.deactivateConfirm(dialog.equipment.code)}
          confirmLabel={tr.equipment.deactivate}
          onConfirm={handleDeactivate}
          onCancel={closeDialog}
          busy={busy}
        />
      )}
    </section>
  );
}
