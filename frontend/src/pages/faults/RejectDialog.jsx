import { useState } from 'react';
import { errorMessage, fieldErrorMessages } from '../../api/errors';
import { rejectWorkOrder } from '../../api/workOrders';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import Modal from '../../components/Modal';

// FR-16: reject a wrong or duplicate report with a mandatory reason. Nothing is deleted.
export default function RejectDialog({ workOrder, onDone, onClose }) {
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!reason.trim()) {
      setError(tr.faults.reasonRequired);
      return;
    }
    setSaving(true);
    try {
      const saved = await rejectWorkOrder(workOrder.id, { reason: reason.trim(), version: workOrder.version });
      onDone(saved, tr.faults.rejected);
    } catch (err) {
      const serverErrors = fieldErrorMessages(err);
      setError(serverErrors.reason ?? '');
      if (!serverErrors.reason) setFormError(errorMessage(err));
      setSaving(false);
    }
  };

  return (
    <Modal title={`${tr.faults.reject} – #${workOrder.id}`} onClose={onClose}>
      <form onSubmit={handleSubmit} noValidate>
        <Alert>{formError}</Alert>
        <p><strong>{workOrder.equipmentCode}</strong> {workOrder.title}</p>
        <FormField id="reason" label={tr.faults.reason} error={error} hint={tr.faults.rejectHint}>
          <textarea id="reason" rows={3} maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} />
        </FormField>
        <div className="form-actions">
          <button type="button" className="btn btn-secondary" onClick={onClose} disabled={saving}>
            {tr.common.cancel}
          </button>
          <button type="submit" className="btn btn-danger" disabled={saving}>{tr.faults.reject}</button>
        </div>
      </form>
    </Modal>
  );
}
