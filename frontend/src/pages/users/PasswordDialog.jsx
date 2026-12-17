import { useState } from 'react';
import { changePassword } from '../../api/users';
import { errorMessage, fieldErrorMessages } from '../../api/errors';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import Modal from '../../components/Modal';

// The supervisor sets or resets a user's password (FR-2).
export default function PasswordDialog({ user, onSaved, onClose }) {
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFormError('');
    if (password.length < 8) {
      setError(tr.users.passwordHint);
      return;
    }
    setSaving(true);
    try {
      await changePassword(user.id, password);
      onSaved();
    } catch (err) {
      const fieldErrors = fieldErrorMessages(err);
      if (fieldErrors.newPassword) setError(fieldErrors.newPassword);
      else setFormError(errorMessage(err));
      setSaving(false);
    }
  };

  return (
    <Modal title={`${tr.users.passwordTitle}: ${user.fullName}`} onClose={onClose}>
      <form onSubmit={handleSubmit} noValidate>
        <Alert>{formError}</Alert>
        <FormField id="newPassword" label={tr.users.newPassword} error={error} hint={tr.users.passwordHint}>
          <input id="newPassword" type="password" autoComplete="new-password" value={password}
                 onChange={(e) => setPassword(e.target.value)} />
        </FormField>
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
