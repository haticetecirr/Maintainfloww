import { tr } from '../../i18n/tr';
import WorkOrderListPage from './WorkOrderListPage';
import { ACTIVE_STATUSES, DONE_STATUSES } from './workOrderUtils';

// FR-19: a technician sees their own work orders, most urgent and earliest target date first
// (the server sorts them).
const TABS = {
  active: { label: tr.workOrders.myActiveTab, filters: { mine: true, status: ACTIVE_STATUSES }, empty: tr.workOrders.myActiveEmpty },
  done: { label: tr.workOrders.myDoneTab, filters: { mine: true, status: DONE_STATUSES }, empty: tr.workOrders.myDoneEmpty },
};

export default function MyWorkOrdersPage() {
  return <WorkOrderListPage title={tr.workOrders.myTitle} tabs={TABS} />;
}
