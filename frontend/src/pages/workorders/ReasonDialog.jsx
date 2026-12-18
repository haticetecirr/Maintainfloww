import { useState } from 'react';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import Modal from '../../components/Modal';

// Asks for the mandatory reason of hold, send back and reopen (FR-17, FR-18).
export default function ReasonDialog({ title, hint, confirmLabel, error, busy, onConfirm, onClose }) {
  const [reason, setReason] = useState('');
  const [fieldError, setFieldError] = useState('');

  const handleSubmit = (e) => {
    e.preventDefault();
    if (!reason.trim()) {
      setFieldError(tr.faults.reasonRequired);
      return;
    }
    setFieldError('');
    onConfirm(reason.trim());
  };

  return (
    <Modal title={title} onClose={onClose}>
      <form onSubmit={handleSubmit} noValidate>
        <Alert>{error}</Alert>
        <FormField id="reason" label={tr.faults.reason} error={fieldError} hint={hint}>
          <textarea id="reason" rows={3} maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} />
        </FormField>
        <div className="form-actions">
          <button type="button" className="btn btn-secondary" onClick={onClose} disabled={busy}>
            {tr.common.cancel}
          </button>
          <button type="submit" className="btn btn-primary" disabled={busy}>{confirmLabel}</button>
        </div>
      </form>
    </Modal>
  );
}
