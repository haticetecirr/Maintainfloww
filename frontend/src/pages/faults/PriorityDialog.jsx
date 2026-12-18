import { useState } from 'react';
import { errorMessage, fieldErrorMessages } from '../../api/errors';
import { changePriority } from '../../api/workOrders';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import Modal from '../../components/Modal';
import { PRIORITIES, needsReason } from './faultUtils';

// FR-12, FR-13, FR-15: the supervisor changes the suggested priority. The server recalculates the
// target date. Once a technician is assigned, a reason is required.
export default function PriorityDialog({ workOrder, onDone, onClose }) {
  const [priority, setPriority] = useState(workOrder.priority);
  const [reason, setReason] = useState('');
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);
  const reasonRequired = needsReason('priority', workOrder.status);

  const handleSubmit = async (e) => {
    e.preventDefault();
    const clientErrors = {};
    if (priority === workOrder.priority) clientErrors.priority = tr.fieldErrors.SamePriority;
    if (reasonRequired && !reason.trim()) clientErrors.reason = tr.faults.reasonRequired;
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    setSaving(true);
    try {
      const saved = await changePriority(workOrder.id, {
        priority, reason: reason.trim() || null, version: workOrder.version,
      });
      onDone(saved, tr.faults.priorityChanged);
    } catch (err) {
      const serverErrors = fieldErrorMessages(err);
      setErrors(serverErrors);
      if (Object.keys(serverErrors).length === 0) setFormError(errorMessage(err));
      setSaving(false);
    }
  };

  return (
    <Modal title={`${tr.faults.changePriority} – #${workOrder.id}`} onClose={onClose}>
      <form onSubmit={handleSubmit} noValidate>
        <Alert>{formError}</Alert>
        <FormField id="priority" label={tr.faults.priority} error={errors.priority}>
          <select id="priority" value={priority} onChange={(e) => setPriority(e.target.value)}>
            {PRIORITIES.map((p) => (
              <option key={p} value={p}>{tr.priorities[p]}</option>
            ))}
          </select>
        </FormField>
        <FormField id="reason" label={tr.faults.reason} error={errors.reason}
                   hint={reasonRequired ? null : tr.faults.reasonOptionalOpen}>
          <textarea id="reason" rows={2} maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} />
        </FormField>
        <div className="form-actions">
          <button type="button" className="btn btn-secondary" onClick={onClose} disabled={saving}>
            {tr.common.cancel}
          </button>
          <button type="submit" className="btn btn-primary" disabled={saving}>{tr.common.save}</button>
        </div>
      </form>
    </Modal>
  );
}
