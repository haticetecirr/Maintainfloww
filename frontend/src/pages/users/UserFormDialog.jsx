import { useState } from 'react';
import { createUser, updateUser } from '../../api/users';
import { errorMessage, fieldErrorMessages } from '../../api/errors';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import Modal from '../../components/Modal';

const ROLES = ['OPERATOR', 'TECHNICIAN', 'SUPERVISOR'];
const SPECIALTIES = ['MECHANICAL', 'ELECTRICAL'];

// Client-side checks give quick feedback; the backend validates again (NFR-4).
function validate(form, isNew) {
  const errors = {};
  if (isNew) {
    if (!form.username.trim()) errors.username = tr.fieldErrors.NotBlank;
    else if (!/^[A-Za-z0-9._-]{3,50}$/.test(form.username.trim())) errors.username = tr.users.usernameHint;
    if (form.password.length < 8) errors.password = tr.users.passwordHint;
  }
  if (form.fullName.trim().length < 2) errors.fullName = tr.fieldErrors.NotBlank;
  if (form.role === 'TECHNICIAN' && !form.specialty) errors.specialty = tr.fieldErrors.NotNull;
  return errors;
}

// Create or edit a user (FR-2). Username and password are set only when creating.
export default function UserFormDialog({ user, onSaved, onClose }) {
  const isNew = !user;
  const [form, setForm] = useState({
    username: '',
    password: '',
    fullName: user?.fullName ?? '',
    role: user?.role ?? 'OPERATOR',
    specialty: user?.specialty ?? '',
  });
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFormError('');
    const clientErrors = validate(form, isNew);
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    const body = {
      fullName: form.fullName.trim(),
      role: form.role,
      specialty: form.role === 'TECHNICIAN' ? form.specialty : null,
    };
    setSaving(true);
    try {
      const saved = isNew
        ? await createUser({ ...body, username: form.username.trim(), password: form.password })
        : await updateUser(user.id, body);
      onSaved(saved, isNew);
    } catch (err) {
      const serverErrors = fieldErrorMessages(err);
      setErrors(serverErrors);
      if (Object.keys(serverErrors).length === 0) setFormError(errorMessage(err));
      setSaving(false);
    }
  };

  return (
    <Modal title={isNew ? tr.users.createTitle : tr.users.editTitle} onClose={onClose}>
      <form onSubmit={handleSubmit} noValidate>
        <Alert>{formError}</Alert>

        {isNew && (
          <>
            <FormField id="username" label={tr.users.username} error={errors.username} hint={tr.users.usernameHint}>
              <input id="username" autoCapitalize="none" value={form.username} onChange={set('username')} />
            </FormField>
            <FormField id="password" label={tr.users.password} error={errors.password} hint={tr.users.passwordHint}>
              <input id="password" type="password" autoComplete="new-password" value={form.password}
                     onChange={set('password')} />
            </FormField>
          </>
        )}

        <FormField id="fullName" label={tr.users.fullName} error={errors.fullName}>
          <input id="fullName" value={form.fullName} onChange={set('fullName')} />
        </FormField>

        <FormField id="role" label={tr.users.role} error={errors.role}>
          <select id="role" value={form.role} onChange={set('role')}>
            {ROLES.map((r) => (
              <option key={r} value={r}>{tr.roles[r]}</option>
            ))}
          </select>
        </FormField>

        {form.role === 'TECHNICIAN' && (
          <FormField id="specialty" label={tr.users.specialty} error={errors.specialty}>
            <select id="specialty" value={form.specialty} onChange={set('specialty')}>
              <option value="">—</option>
              {SPECIALTIES.map((s) => (
                <option key={s} value={s}>{tr.specialties[s]}</option>
              ))}
            </select>
          </FormField>
        )}

        <div className="form-actions">
          <button type="button" className="btn btn-secondary" onClick={onClose} disabled={saving}>
            {tr.common.cancel}
          </button>
          <button type="submit" className="btn btn-primary" disabled={saving}>
            {tr.common.save}
          </button>
        </div>
      </form>
    </Modal>
  );
}
