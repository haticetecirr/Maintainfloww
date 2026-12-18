import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { errorMessage } from '../../api/errors';
import { listWorkOrders } from '../../api/workOrders';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FaultTable from '../faults/FaultTable';

// A work order list with tabs, shared by "İşlerim" (technician) and "İş emirleri" (supervisor).
// tabs: { key: { label, filters, empty } }. "Ayrıntılar" opens the work order page.
export default function WorkOrderListPage({ title, tabs, showReporter = false }) {
  const navigate = useNavigate();
  const [tab, setTab] = useState(Object.keys(tabs)[0]);
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let ignore = false;
    setLoading(true);
    listWorkOrders(tabs[tab].filters)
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
  }, [tab, tabs]);

  return (
    <section>
      <div className="page-header">
        <h1>{title}</h1>
      </div>

      <div className="tabs" role="group">
        {Object.entries(tabs).map(([key, t]) => (
          <button key={key} type="button" className="btn btn-small" aria-pressed={tab === key}
                  onClick={() => setTab(key)}>
            {t.label}
          </button>
        ))}
      </div>

      <Alert>{error}</Alert>

      {loading && items.length === 0 ? (
        <p>{tr.common.loading}</p>
      ) : items.length === 0 ? (
        <p className="muted">{tabs[tab].empty}</p>
      ) : (
        <FaultTable items={items} showReporter={showReporter}
                    onOpen={(wo) => navigate(`/work-orders/${wo.id}`)} />
      )}
    </section>
  );
}
