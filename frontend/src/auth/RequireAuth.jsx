import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from './AuthContext';
import ForbiddenPage from '../pages/ForbiddenPage';

// Route guard: anonymous users go to Login; users without one of the given roles see a 403 page.
// The backend checks roles too (NFR-3); this guard only keeps the menus and pages tidy.
export default function RequireAuth({ roles }) {
  const { isAuthenticated, hasRole } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }
  if (roles && !hasRole(...roles)) {
    return <ForbiddenPage />;
  }
  return <Outlet />;
}
