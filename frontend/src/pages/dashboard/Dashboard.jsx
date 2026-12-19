import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getDashboard } from '../../api/dashboard';
import { errorMessage } from '../../api/errors';
import { tr } from '../../i18n/tr';
import { formatDate, formatDateTime } from '../../utils/format';
import Alert from '../../components/Alert';
import Badge from '../../components/Badge';
import WorkOrderStatusBadge from '../../components/WorkOrderStatusBadge';

// UC-14, FR-30, FR-31: the shared dashboard for every role. Figures that need attention are red
// with text (NFR-10). Each list links to the work order or equipment page.
export default function Dashboard() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    getDashboard().then(setData).catch((err) => setError(errorMessage(err)));
  }, []);

  if (error) return <Alert>{error}</Alert>;
  if (!data) return <p>{tr.common.loading}</p>;

  const d = tr.dashboard;
  const tiles = [
    { key: 'open', label: d.openWorkOrders, value: data.openWorkOrders },
    { key: 'overdue', label: d.overdueWorkOrders, value: data.overdueWorkOrders, alert: true },
    { key: 'outOfOrder', label: d.outOfOrder, value: data.outOfOrderEquipment.length, alert: true },
    { key: 'repeated', label: d.repeatedFailures, value: data.repeatedFailures.length, alert: true },
    { key: 'pmDue', label: d.plannedDue, value: data.plannedDueNext7Days.length },
    { key: 'pmOverdue', label: d.overduePlanned, value: data.overduePlanned.length, alert: true },
    { key: 'reopened', label: d.reopened, value: data.reopened.length },
    { key: 'onHold', label: d.onHold, value: data.onHold.length },
  ];

  return (
    <div className="dashboard">
      <div className="stat-grid">
        {tiles.map((t) => (
          <div key={t.key} className={`card stat ${t.alert && t.value > 0 ? 'stat-alert' : ''}`}
               data-testid={`stat-${t.key}`}>
            <span className="stat-value">{t.value}</span>
            <span className="stat-label">{t.label}</span>
          </div>
        ))}
      </div>

      <div className="dashboard-grid">
        <Panel title={d.outOfOrder} empty={d.noOutOfOrder} items={data.outOfOrderEquipment}
               render={(e) => (
                 <li key={e.id}>
                   <Link to={`/equipment/${e.id}`}><strong>{e.code}</strong> {e.name}</Link>
                   <span className="muted"> · {e.location}</span>
                   {e.criticality === 'CRITICAL' && <> <Badge tone="red">{tr.criticality.CRITICAL}</Badge></>}
                 </li>
               )} />

        <Panel title={d.repeatedFailures} empty={d.noRepeated} items={data.repeatedFailures}
               render={(e) => (
                 <li key={e.id}>
                   <Link to={`/equipment/${e.id}`}><strong>{e.code}</strong> {e.name}</Link>{' '}
                   <Badge tone="red">{tr.equipment.faultCount(e.faultCount90Days)}</Badge>
                 </li>
               )} />

        <Panel title={d.overduePlanned} empty={d.noOverduePlanned} items={data.overduePlanned}
               render={(wo) => <WorkOrderItem key={wo.id} wo={wo} date={d.plannedOn(formatDate(wo.plannedDate))} />} />

        <Panel title={d.plannedDue} empty={d.noPlannedDue} items={data.plannedDueNext7Days}
               render={(wo) => <WorkOrderItem key={wo.id} wo={wo} date={d.plannedOn(formatDate(wo.plannedDate))} />} />

        <Panel title={d.reopened} empty={d.noReopened} items={data.reopened}
               render={(wo) => <WorkOrderItem key={wo.id} wo={wo} date={d.reopenCount(wo.reopenCount)} />} />

        <Panel title={d.onHold} empty={d.noOnHold} items={data.onHold}
               render={(wo) => <WorkOrderItem key={wo.id} wo={wo} date={d.target(formatDateTime(wo.targetDate))} />} />

        <section className="card dashboard-panel">
          <h2>{d.workload}</h2>
          {data.technicianWorkload.length === 0 ? (
            <p className="muted">{d.noTechnicians}</p>
          ) : (
            <table className="table compact">
              <thead>
                <tr>
                  <th>{d.technician}</th>
                  <th>{d.specialty}</th>
                  <th>{d.openCount}</th>
                </tr>
              </thead>
              <tbody>
                {data.technicianWorkload.map((t) => (
                  <tr key={t.technicianId}>
                    <td>{t.fullName}</td>
                    <td>{tr.specialties[t.specialty] ?? ''}</td>
                    <td><strong>{t.openWorkOrders}</strong></td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>
      </div>
      <p className="muted small">{d.updatedAt(formatDateTime(data.generatedAt))}</p>
    </div>
  );
}

function Panel({ title, empty, items, render }) {
  return (
    <section className="card dashboard-panel">
      <h2>{title} <span className="muted">({items.length})</span></h2>
      {items.length === 0 ? <p className="muted">{empty}</p> : <ul className="plain-list">{items.map(render)}</ul>}
    </section>
  );
}

function WorkOrderItem({ wo, date }) {
  return (
    <li>
      <Link to={`/work-orders/${wo.id}`}>
        <strong>#{wo.id}</strong> {wo.equipmentCode} – {wo.type === 'FAULT' ? wo.title : tr.workOrderTypes.PLANNED}
      </Link>
      <div className="badge-row">
        <WorkOrderStatusBadge status={wo.status} overdue={wo.overdue} />
        <span className="muted">{date}</span>
        {wo.technicianName && <span className="muted">· {wo.technicianName}</span>}
      </div>
    </li>
  );
}
