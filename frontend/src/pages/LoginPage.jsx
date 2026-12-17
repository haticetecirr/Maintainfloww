import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { errorMessage } from '../api/errors';
import { tr } from '../i18n/tr';
import Alert from '../components/Alert';
import FormField from '../components/FormField';

// UC-1: log in with a personal username and password (FR-1).
export default function LoginPage() {
  const { login, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await login(username.trim(), password);
      navigate(location.state?.from ?? '/', { replace: true });
    } catch (err) {
      const status = err.response?.status;
      setError(status === 401 ? tr.login.invalidCredentials : errorMessage(err));
      setSubmitting(false);
    }
  };

  return (
    <div className="login-page">
      <form className="card login-card" onSubmit={handleSubmit} noValidate>
        <h1 className="login-brand">{tr.appName}</h1>
        <p className="muted">{tr.appTagline}</p>
        <h2>{tr.login.title}</h2>

        <Alert>{error}</Alert>

        <FormField id="username" label={tr.login.username}>
          <input
            id="username"
            autoComplete="username"
            autoCapitalize="none"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            required
          />
        </FormField>
        <FormField id="password" label={tr.login.password}>
          <input
            id="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
          />
        </FormField>

        <button
          type="submit"
          className="btn btn-primary btn-block"
          disabled={submitting || !username.trim() || !password}
        >
          {submitting ? tr.login.submitting : tr.login.submit}
        </button>
      </form>
    </div>
  );
}
