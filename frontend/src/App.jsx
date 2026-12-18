import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import RequireAuth from './auth/RequireAuth';
import Layout from './components/Layout';
import EquipmentDetailPage from './pages/equipment/EquipmentDetailPage';
import EquipmentListPage from './pages/equipment/EquipmentListPage';
import MyReportsPage from './pages/faults/MyReportsPage';
import ReportFaultPage from './pages/faults/ReportFaultPage';
import ReviewQueuePage from './pages/faults/ReviewQueuePage';
import HomePage from './pages/HomePage';
import LoginPage from './pages/LoginPage';
import PlannedMaintenancePage from './pages/maintenance/PlannedMaintenancePage';
import NotFoundPage from './pages/NotFoundPage';
import NotificationsPage from './pages/notifications/NotificationsPage';
import UsersPage from './pages/users/UsersPage';
import MyWorkOrdersPage from './pages/workorders/MyWorkOrdersPage';
import WorkOrderDetailPage from './pages/workorders/WorkOrderDetailPage';
import WorkOrdersPage from './pages/workorders/WorkOrdersPage';

// Routes of the application. Every module has replaced its ComingSoonPage with its own page.
export function AppRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      <Route element={<RequireAuth />}>
        <Route element={<Layout />}>
          <Route index element={<HomePage />} />

          {/* Module 2: equipment management */}
          <Route path="equipment" element={<EquipmentListPage />} />
          <Route path="equipment/:id" element={<EquipmentDetailPage />} />

          {/* Module 3: fault reporting, priority and assignment */}
          <Route path="faults/new" element={<ReportFaultPage />} />
          <Route element={<RequireAuth roles={['OPERATOR']} />}>
            <Route path="my-reports" element={<MyReportsPage />} />
          </Route>
          <Route element={<RequireAuth roles={['SUPERVISOR']} />}>
            <Route path="review" element={<ReviewQueuePage />} />
          </Route>

          {/* Module 4: work order lifecycle and audit log */}
          <Route path="work-orders/:id" element={<WorkOrderDetailPage />} />
          <Route element={<RequireAuth roles={['TECHNICIAN']} />}>
            <Route path="my-work-orders" element={<MyWorkOrdersPage />} />
          </Route>
          <Route element={<RequireAuth roles={['SUPERVISOR']} />}>
            <Route path="work-orders" element={<WorkOrdersPage />} />
          </Route>

          {/* Module 5: planned maintenance, notifications and dashboard */}
          {/* The dashboard is on the home page (HomePage). */}
          <Route path="postponed" element={<PlannedMaintenancePage />} />
          <Route path="notifications" element={<NotificationsPage />} />

          {/* Module 1: user management */}
          <Route element={<RequireAuth roles={['SUPERVISOR']} />}>
            <Route path="users" element={<UsersPage />} />
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Route>
    </Routes>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </AuthProvider>
  );
}
