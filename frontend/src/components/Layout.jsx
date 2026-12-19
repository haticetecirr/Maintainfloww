import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { tr } from '../i18n/tr';
import { menuFor } from './menu';
import NotificationBell from './NotificationBell';

// Page frame after login: header with user and logout, side menu on desktop,
// collapsible menu on phones (NFR-6).
export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="layout">
      <header className="topbar">
        <button
          type="button"
          className="menu-toggle"
          aria-label={tr.layout.menu}
          aria-expanded={menuOpen}
          onClick={() => setMenuOpen((open) => !open)}
        >
          ☰
        </button>
        <span className="brand">{tr.appName}</span>
        <div className="topbar-user">
          <NotificationBell />
          <span className="user-name">
            {user.fullName} <small>· {tr.roles[user.role]}</small>
          </span>
          <button type="button" className="btn btn-secondary" onClick={handleLogout}>
            {tr.layout.logout}
          </button>
        </div>
      </header>

      <div className="layout-body">
        <nav className={`sidebar ${menuOpen ? 'open' : ''}`} aria-label={tr.layout.menu}>
          {menuFor(user.role).map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              end={item.path === '/'}
              className="nav-link"
              onClick={() => setMenuOpen(false)}
            >
              {item.label}
            </NavLink>
          ))}
        </nav>
        <main className="content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
