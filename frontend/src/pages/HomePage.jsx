import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { menuFor } from '../components/menu';
import { tr } from '../i18n/tr';
import Dashboard from './dashboard/Dashboard';

// Start page after login: large shortcuts to the user's own menus and the shared dashboard
// (FR-30), which every role sees.
export default function HomePage() {
  const { user } = useAuth();
  const shortcuts = menuFor(user.role).filter((item) => item.path !== '/');

  return (
    <section>
      <h1>
        {tr.home.welcome}, {user.fullName}
      </h1>
      <p className="muted">{tr.home.intro}</p>
      <div className="shortcut-grid">
        {shortcuts.map((item) => (
          <Link key={item.path} to={item.path} className="shortcut card">
            {item.label}
          </Link>
        ))}
      </div>

      <h2 className="section-title">{tr.dashboard.title}</h2>
      <Dashboard />
    </section>
  );
}
