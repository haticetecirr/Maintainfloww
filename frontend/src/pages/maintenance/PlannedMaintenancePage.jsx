import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../auth/AuthContext';
import { errorMessage } from '../../api/errors';
import { listPostponed } from '../../api/maintenance';
import { listWorkOrders } from '../../api/workOrders';
import { tr } from '../../i18n/tr';
import { formatDate } from '../../utils/format';
import Alert from '../../components/Alert';
import Badge from '../../components/Badge';
import WorkOrderStatusBadge from '../../components/WorkOrderStatusBadge';
import AssignDialog from '../faults/AssignDialog';
import FaultTable from '../faults/FaultTable';
import PlannedDateDialog from './PlannedDateDialog';
import { isRescheduled } from './maintenanceUtils';

// UC-11, UC-12: planned maintenance for every role.
// - "Ertelenen bakımlar" (FR-27): On Hold or late planned work, with original and new date; the
//   supervisor sets a new date.
// - "Atama bekleyen" (FR-23, supervisor): planned work orders created by the daily job; assign them.
// - "Tüm planlı bakımlar": every planned work order that is still to do; overdue in red (FR-24).
export default function PlannedMaintenancePage() {
  const { user } = useAuth();
  const isSupervisor = user.role === 'SUPERVISOR';
  const navigate = useNavigate();
  const tabs = [
    ['postponed', tr.maintenance.postponedTab],
    ...(isSupervisor ? [['open', tr.maintenance.openTab]] : []),
    ['all', tr.maintenance.allTab],
  ];
  const [tab, setTab] = useState('postponed');
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  // dialog: { type: 'date', item } | { type: 'assign', workOrder }
  const [dialog, setDialog] = useState(null);

  const load = useCallback(() => {
    setLoading(true);
    const request = tab === 'postponed'
      ? listPostponed()
      : listWorkOrders({ type: 'PLANNED', status: tab === 'open' ? ['OPEN'] : ['OPEN', 'ASSIGNED', 'IN_PROGRESS', 'ON_HOLD'] });
    return request
      .then((data) => {
        setItems(data);
        setError('');
      })
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, [tab]);

  useEffect(() => {
    load();
  }, [load]);

  const handleDone = (_saved, message) => {
    setDialog(null);
    setSuccess(message);
    load();
  };

  const empty = { postponed: tr.maintenance.postponedEmpty, open: tr.maintenance.openEmpty, all: tr.maintenance.allEmpty };

  return (
    <section>
      <div className="page-header">
        <h1>{tr.maintenance.title}</h1>
      </div>
      <p className="muted">{tr.maintenance.intro}</p>

      <div className="tabs" role="group">
        {tabs.map(([key, label]) => (
          <button key={key} type="button" className="btn btn-small" aria-pressed={tab === key}
                  onClick={() => { setTab(key); setSuccess(''); }}>
            {label}
          </button>
        ))}
      </div>

      <Alert type="success">{success}</Alert>
      <Alert>{error}</Alert>

      {loading && items.length === 0 ? (
        <p>{tr.common.loading}</p>
      ) : items.length === 0 ? (
        <p className="muted">{empty[tab]}</p>
      ) : tab === 'postponed' ? (
        <PostponedTable items={items} isSupervisor={isSupervisor}
                        onOpen={(id) => navigate(`/work-orders/${id}`)}
                        onNewDate={(item) => setDialog({ type: 'date', item })} />
      ) : (
        <FaultTable items={items} onOpen={(wo) => navigate(`/work-orders/${wo.id}`)}
                    renderActions={isSupervisor ? (wo) => (
                      <button type="button" className="btn btn-small btn-primary"
                              onClick={() => setDialog({ type: 'assign', workOrder: wo })}>
                        {wo.status === 'OPEN' ? tr.faults.assign : tr.faults.reassign}
                      </button>
                    ) : undefined} />
      )}

      {dialog?.type === 'date' && (
        <PlannedDateDialog item={dialog.item} onDone={handleDone} onClose={() => setDialog(null)} />
      )}
      {dialog?.type === 'assign' && (
        <AssignDialog workOrder={dialog.workOrder} onDone={handleDone} onClose={() => setDialog(null)} />
      )}
    </section>
  );
}

function PostponedTable({ items, isSupervisor, onOpen, onNewDate }) {
  return (
    <div className="table-wrapper">
      <table className="table">
        <thead>
          <tr>
            <th>{tr.faults.workOrder}</th>
            <th>{tr.faults.equipment}</th>
            <th>{tr.faults.status}</th>
            <th>{tr.maintenance.originalDate}</th>
            <th>{tr.maintenance.currentDate}</th>
            <th>{tr.faults.technician}</th>
            <th>{tr.common.actions}</th>
          </tr>
        </thead>
        <tbody>
          {items.map((item) => {
            const wo = item.workOrder;
            return (
              <tr key={wo.id}>
                <td data-label={tr.faults.workOrder}>
                  <strong>#{wo.id}</strong> {tr.workOrderTypes.PLANNED}
                  {item.interruptedById && (
                    <div className="muted">
                      {tr.maintenance.interruptedBy}{' '}
                      <Link to={`/work-orders/${item.interruptedById}`}>
                        #{item.interruptedById} {item.interruptedByTitle}
                      </Link>
                    </div>
                  )}
                </td>
                <td data-label={tr.faults.equipment}>
                  <strong>{wo.equipmentCode}</strong> {wo.equipmentName}
                </td>
                <td data-label={tr.faults.status}>
                  <WorkOrderStatusBadge status={wo.status} overdue={wo.overdue} />
                </td>
                <td data-label={tr.maintenance.originalDate}>
                  {formatDate(item.originalPlannedDate)}
                  {item.daysLate > 0 && <div><Badge tone="red">{tr.maintenance.daysLate(item.daysLate)}</Badge></div>}
                </td>
                <td data-label={tr.maintenance.currentDate}>
                  {isRescheduled(item) ? <strong>{formatDate(item.plannedDate)}</strong> : tr.maintenance.notRescheduled}
                </td>
                <td data-label={tr.faults.technician}>{wo.technicianName ?? tr.faults.notAssigned}</td>
                <td data-label={tr.common.actions}>
                  <div className="row-actions">
                    <button type="button" className="btn btn-small" onClick={() => onOpen(wo.id)}>
                      {tr.faults.details}
                    </button>
                    {isSupervisor && (
                      <button type="button" className="btn btn-small btn-primary" onClick={() => onNewDate(item)}>
                        {tr.maintenance.newDate}
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
