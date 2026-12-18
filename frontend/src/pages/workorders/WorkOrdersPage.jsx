import { tr } from '../../i18n/tr';
import WorkOrderListPage from './WorkOrderListPage';
import { ACTIVE_STATUSES } from './workOrderUtils';

// UC-10: the supervisor finds completed work orders to check and close, follows the active ones
// and reopens closed ones from the work order page (FR-17, FR-18).
const TABS = {
  completed: { label: tr.workOrders.completedTab, filters: { status: ['COMPLETED'] }, empty: tr.workOrders.completedEmpty },
  active: { label: tr.workOrders.activeTab, filters: { status: ACTIVE_STATUSES }, empty: tr.workOrders.activeEmpty },
  closed: { label: tr.workOrders.closedTab, filters: { status: ['CLOSED'] }, empty: tr.workOrders.closedEmpty },
};

export default function WorkOrdersPage() {
  return <WorkOrderListPage title={tr.workOrders.listTitle} tabs={TABS} showReporter />;
}
