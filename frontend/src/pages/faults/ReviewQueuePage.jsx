import { useEffect, useState } from 'react';
import { errorMessage } from '../../api/errors';
import { listWorkOrders } from '../../api/workOrders';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import AssignDialog from './AssignDialog';
import FaultDetailDialog from './FaultDetailDialog';
import FaultTable from './FaultTable';
import PriorityDialog from './PriorityDialog';
import RejectDialog from './RejectDialog';
import { ACTIVE_STATUSES } from './faultUtils';

const TABS = {
  new: { label: tr.faults.newTab, filters: { type: 'FAULT', status: ['OPEN'] }, empty: tr.faults.reviewEmpty },
  active: { label: tr.faults.activeTab, filters: { status: ACTIVE_STATUSES }, empty: tr.faults.activeEmpty },
};

// UC-7 and UC-8: the supervisor reviews new reports (FR-11), accepts or changes the priority
// (FR-12, FR-13), assigns or reassigns a technician (FR-14, FR-15, FR-26) or rejects (FR-16).
// The list is sorted by priority and target date by the server.
export default function ReviewQueuePage() {
  const [tab, setTab] = useState('new');
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  // dialog: { type: 'detail' | 'assign' | 'priority' | 'reject', workOrder }
  const [dialog, setDialog] = useState(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let ignore = false;
    setLoading(true);
    listWorkOrders(TABS[tab].filters)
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
  }, [tab, reloadKey]);

  const close = () => setDialog(null);

  const handleDone = (saved, message) => {
    setSuccess(message);
    setError('');
    close();
    setReloadKey((k) => k + 1);
  };

  const actions = (wo) => (
    <>
      <button type="button" className="btn btn-small btn-primary"
              onClick={() => setDialog({ type: 'assign', workOrder: wo })}>
        {wo.status === 'OPEN' ? tr.faults.assign : tr.faults.reassign}
      </button>
      <button type="button" className="btn btn-small" onClick={() => setDialog({ type: 'priority', workOrder: wo })}>
        {tr.faults.changePriority}
      </button>
      {wo.status === 'OPEN' && (
        <button type="button" className="btn btn-small btn-danger"
                onClick={() => setDialog({ type: 'reject', workOrder: wo })}>
          {tr.faults.reject}
        </button>
      )}
    </>
  );

  return (
    <section>
      <div className="page-header">
        <h1>{tr.faults.reviewTitle}</h1>
      </div>

      <div className="tabs" role="group">
        {Object.entries(TABS).map(([key, t]) => (
          <button key={key} type="button" className="btn btn-small" aria-pressed={tab === key}
                  onClick={() => setTab(key)}>
            {t.label}
          </button>
        ))}
      </div>

      <Alert>{error}</Alert>
      <Alert type="success">{success}</Alert>

      {loading && items.length === 0 ? (
        <p>{tr.common.loading}</p>
      ) : items.length === 0 ? (
        <p className="muted">{TABS[tab].empty}</p>
      ) : (
        <FaultTable items={items} showReporter renderActions={actions}
                    onOpen={(wo) => setDialog({ type: 'detail', workOrder: wo })} />
      )}

      {dialog?.type === 'detail' && <FaultDetailDialog id={dialog.workOrder.id} onClose={close} />}
      {dialog?.type === 'assign' && <AssignDialog workOrder={dialog.workOrder} onDone={handleDone} onClose={close} />}
      {dialog?.type === 'priority' && (
        <PriorityDialog workOrder={dialog.workOrder} onDone={handleDone} onClose={close} />
      )}
      {dialog?.type === 'reject' && <RejectDialog workOrder={dialog.workOrder} onDone={handleDone} onClose={close} />}
    </section>
  );
}
