import { useState } from 'react';
import { errorMessage, fieldErrorMessages } from '../../api/errors';
import { changePlannedDate } from '../../api/maintenance';
import { tr } from '../../i18n/tr';
import { formatDate } from '../../utils/format';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import Modal from '../../components/Modal';
import { todayIso } from './maintenanceUtils';

// FR-27: the supervisor sets a new date for postponed maintenance. The original date is kept.
export default function PlannedDateDialog({ item, onDone, onClose }) {
  const wo = item.workOrder;
  const [plannedDate, setPlannedDate] = useState('');
  const [reason, setReason] = useState('');
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    const clientErrors = {};
    if (!plannedDate) clientErrors.plannedDate = tr.maintenance.dateRequired;
    else if (plannedDate < todayIso()) clientErrors.plannedDate = tr.fieldErrors.PastDate;
    else if (plannedDate === item.plannedDate) clientErrors.plannedDate = tr.fieldErrors.SameDate;
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    setSaving(true);
    setFormError('');
    try {
      const saved = await changePlannedDate(wo.id, { plannedDate, reason: reason.trim() || null, version: wo.version });
      onDone(saved, tr.maintenance.dateChanged(formatDate(plannedDate)));
    } catch (err) {
      const serverErrors = fieldErrorMessages(err);
      setErrors(serverErrors);
      if (Object.keys(serverErrors).length === 0) setFormError(errorMessage(err));
      setSaving(false);
    }
  };

  return (
    <Modal title={`${tr.maintenance.newDate} – #${wo.id}`} onClose={onClose}>
      <form onSubmit={handleSubmit} noValidate>
        <Alert>{formError}</Alert>
        <p>
          <strong>{wo.equipmentCode}</strong> {wo.equipmentName}
          <br />
          <span className="muted">
            {tr.maintenance.originalDate}: {formatDate(item.originalPlannedDate)} · {tr.maintenance.currentDate}:{' '}
            {formatDate(item.plannedDate)}
          </span>
        </p>
        <FormField id="plannedDate" label={tr.maintenance.newDate} error={errors.plannedDate}>
          <input id="plannedDate" type="date" min={todayIso()} value={plannedDate}
                 onChange={(e) => setPlannedDate(e.target.value)} />
        </FormField>
        <FormField id="reason" label={tr.maintenance.reasonOptional}>
          <textarea id="reason" rows={2} maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} />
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
