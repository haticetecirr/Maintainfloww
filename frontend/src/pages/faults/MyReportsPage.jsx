import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { errorMessage } from '../../api/errors';
import { listWorkOrders } from '../../api/workOrders';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FaultDetailDialog from './FaultDetailDialog';
import FaultTable from './FaultTable';

const TABS = {
  mine: { label: tr.faults.myReportsTab, filters: { mine: true, type: 'FAULT' }, empty: tr.faults.myReportsEmpty },
  open: { label: tr.faults.allOpenTab, filters: { type: 'FAULT', active: true }, empty: tr.faults.allOpenEmpty },
};

// UC-6: an operator follows their own reports (status, priority, technician, target date) and
// sees all open faults read-only (FR-10).
export default function MyReportsPage() {
  const [tab, setTab] = useState('mine');
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [openId, setOpenId] = useState(null);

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
  }, [tab]);

  return (
    <section>
      <div className="page-header">
        <h1>{tr.faults.myReportsTitle}</h1>
        <Link className="btn btn-primary" to="/faults/new">{tr.faults.newReport}</Link>
      </div>

      <div className="tabs" role="group">
        {Object.entries(TABS).map(([key, t]) => (
          <button key={key} type="button" className="btn btn-small" aria-pressed={tab === key}
                  onClick={() => setTab(key)}>
            {t.label}
          </button>
        ))}
      </div>
      {tab === 'open' && <p className="muted">{tr.faults.readOnlyHint}</p>}

      <Alert>{error}</Alert>
      {loading && items.length === 0 ? (
        <p>{tr.common.loading}</p>
      ) : items.length === 0 ? (
        <p className="muted">{TABS[tab].empty}</p>
      ) : (
        <FaultTable items={items} onOpen={(wo) => setOpenId(wo.id)} showReporter={tab === 'open'} />
      )}

      {openId && <FaultDetailDialog id={openId} onClose={() => setOpenId(null)} />}
    </section>
  );
}
