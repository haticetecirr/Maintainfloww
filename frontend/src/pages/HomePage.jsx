import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { menuFor } from '../components/menu';
import { tr } from '../i18n/tr';

// Start page after login with large shortcuts to the user's own menus.
// The dashboard module (FR-30) can replace this page.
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
    </section>
  );
}
