import { tr } from '../../i18n/tr';
import { formatDateTime } from '../../utils/format';
import Badge from '../../components/Badge';
import PriorityBadge from '../../components/PriorityBadge';
import WorkOrderStatusBadge from '../../components/WorkOrderStatusBadge';

// Fault list used by "My reports" and the review queue (FR-10, FR-11). Status, priority and
// overdue are shown with color and text (NFR-10). renderActions adds buttons per row.
export default function FaultTable({ items, onOpen, renderActions, showReporter = false }) {
  return (
    <div className="table-wrapper">
      <table className="table">
        <thead>
          <tr>
            <th>{tr.faults.workOrder}</th>
            <th>{tr.faults.equipment}</th>
            <th>{tr.faults.status}</th>
            <th>{tr.faults.technician}</th>
            <th>{tr.faults.targetDate}</th>
            {showReporter && <th>{tr.faults.reporter}</th>}
            <th>{tr.common.actions}</th>
          </tr>
        </thead>
        <tbody>
          {items.map((wo) => (
            <tr key={wo.id} className={wo.priority === 'URGENT' ? 'row-urgent' : ''}>
              <td data-label={tr.faults.workOrder}>
                <strong>#{wo.id}</strong> {wo.type === 'FAULT' ? wo.title : tr.workOrderTypes.PLANNED}
                <div className="badge-row">
                  <PriorityBadge priority={wo.priority} />
                  {wo.safetyRisk && <Badge tone="red">{tr.faults.safetyRiskBadge}</Badge>}
                  {wo.impact && <span className="muted">{tr.impacts[wo.impact]}</span>}
                </div>
              </td>
              <td data-label={tr.faults.equipment}>
                <strong>{wo.equipmentCode}</strong> {wo.equipmentName}
              </td>
              <td data-label={tr.faults.status}>
                <WorkOrderStatusBadge status={wo.status} overdue={wo.overdue} />
              </td>
              <td data-label={tr.faults.technician}>{wo.technicianName ?? tr.faults.notAssigned}</td>
              <td data-label={tr.faults.targetDate}>{formatDateTime(wo.targetDate)}</td>
              {showReporter && (
                <td data-label={tr.faults.reporter}>
                  {wo.reporterName}
                  <div className="muted">{formatDateTime(wo.createdAt)}</div>
                </td>
              )}
              <td data-label={tr.common.actions} className="actions-cell">
                <div className="row-actions">
                  <button type="button" className="btn btn-small" onClick={() => onOpen(wo)}>
                    {tr.faults.details}
                  </button>
                  {renderActions?.(wo)}
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
