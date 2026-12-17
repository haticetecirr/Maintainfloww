import { useCallback, useEffect, useMemo, useState } from 'react';
import { deactivateUser, listUsers } from '../../api/users';
import { errorMessage } from '../../api/errors';
import { useAuth } from '../../auth/AuthContext';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import Badge from '../../components/Badge';
import ConfirmDialog from '../../components/ConfirmDialog';
import PasswordDialog from './PasswordDialog';
import UserFormDialog from './UserFormDialog';

// UC-2: the supervisor manages user accounts (FR-2).
export default function UsersPage() {
  const { user: me } = useAuth();
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [search, setSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  // dialog: { type: 'form' | 'password' | 'deactivate', user? }
  const [dialog, setDialog] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setUsers(await listUsers());
      setError('');
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const visibleUsers = useMemo(() => {
    const q = search.trim().toLocaleLowerCase('tr');
    return users.filter(
      (u) =>
        (!roleFilter || u.role === roleFilter) &&
        (!q ||
          u.fullName.toLocaleLowerCase('tr').includes(q) ||
          u.username.toLocaleLowerCase('tr').includes(q)),
    );
  }, [users, search, roleFilter]);

  const closeDialog = () => setDialog(null);

  const handleSaved = (saved, isNew) => {
    setUsers((list) => (isNew ? [...list, saved] : list.map((u) => (u.id === saved.id ? saved : u))));
    setSuccess(isNew ? tr.users.created : tr.users.updated);
    setError('');
    closeDialog();
  };

  const handleDeactivate = async () => {
    setBusy(true);
    try {
      const saved = await deactivateUser(dialog.user.id);
      setUsers((list) => list.map((u) => (u.id === saved.id ? saved : u)));
      setSuccess(tr.users.deactivated);
      setError('');
    } catch (err) {
      setError(errorMessage(err));
      setSuccess('');
    } finally {
      setBusy(false);
      closeDialog();
    }
  };

  return (
    <section>
      <div className="page-header">
        <h1>{tr.users.title}</h1>
        <button type="button" className="btn btn-primary" onClick={() => setDialog({ type: 'form' })}>
          {tr.users.add}
        </button>
      </div>

      <Alert>{error}</Alert>
      <Alert type="success">{success}</Alert>

      <div className="filters">
        <input
          type="search"
          placeholder={tr.users.search}
          aria-label={tr.users.search}
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        <select aria-label={tr.users.role} value={roleFilter} onChange={(e) => setRoleFilter(e.target.value)}>
          <option value="">{tr.users.allRoles}</option>
          {Object.entries(tr.roles).map(([value, label]) => (
            <option key={value} value={value}>{label}</option>
          ))}
        </select>
      </div>

      {loading ? (
        <p>{tr.common.loading}</p>
      ) : visibleUsers.length === 0 ? (
        <p className="muted">{tr.users.empty}</p>
      ) : (
        <div className="table-wrapper">
          <table className="table">
            <thead>
              <tr>
                <th>{tr.users.fullName}</th>
                <th>{tr.users.username}</th>
                <th>{tr.users.role}</th>
                <th>{tr.users.specialty}</th>
                <th>{tr.users.status}</th>
                <th>{tr.common.actions}</th>
              </tr>
            </thead>
            <tbody>
              {visibleUsers.map((u) => (
                <tr key={u.id} className={u.active ? '' : 'row-inactive'}>
                  <td data-label={tr.users.fullName}>
                    {u.fullName} {u.id === me.id && <small className="muted">{tr.users.you}</small>}
                  </td>
                  <td data-label={tr.users.username}>{u.username}</td>
                  <td data-label={tr.users.role}>{tr.roles[u.role]}</td>
                  <td data-label={tr.users.specialty}>{u.specialty ? tr.specialties[u.specialty] : '—'}</td>
                  <td data-label={tr.users.status}>
                    <Badge tone={u.active ? 'green' : 'gray'}>{u.active ? tr.users.active : tr.users.inactive}</Badge>
                  </td>
                  <td data-label={tr.common.actions}>
                    {u.active && (
                      <div className="row-actions">
                        <button type="button" className="btn btn-small" onClick={() => setDialog({ type: 'form', user: u })}>
                          {tr.common.edit}
                        </button>
                        <button type="button" className="btn btn-small" onClick={() => setDialog({ type: 'password', user: u })}>
                          {tr.users.resetPassword}
                        </button>
                        {u.id !== me.id && (
                          <button type="button" className="btn btn-small btn-danger"
                                  onClick={() => setDialog({ type: 'deactivate', user: u })}>
                            {tr.users.deactivate}
                          </button>
                        )}
                      </div>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {dialog?.type === 'form' && (
        <UserFormDialog user={dialog.user} onSaved={handleSaved} onClose={closeDialog} />
      )}
      {dialog?.type === 'password' && (
        <PasswordDialog
          user={dialog.user}
          onSaved={() => {
            setSuccess(tr.users.passwordChanged);
            closeDialog();
          }}
          onClose={closeDialog}
        />
      )}
      {dialog?.type === 'deactivate' && (
        <ConfirmDialog
          title={tr.users.deactivate}
          message={tr.users.deactivateConfirm(dialog.user.fullName)}
          confirmLabel={tr.users.deactivate}
          onConfirm={handleDeactivate}
          onCancel={closeDialog}
          busy={busy}
        />
      )}
    </section>
  );
}
