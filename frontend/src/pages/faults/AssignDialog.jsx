import { useEffect, useState } from 'react';
import { errorMessage, fieldErrorMessages } from '../../api/errors';
import { listTechnicians } from '../../api/users';
import { assignWorkOrder } from '../../api/workOrders';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import Modal from '../../components/Modal';
import { needsReason } from './faultUtils';

// FR-14, FR-15, FR-26: choose a technician by specialty and open workload. Reassigning needs a
// reason. An urgent fault for a technician in the middle of planned maintenance needs a
// confirmation; then the planned work goes On Hold.
export default function AssignDialog({ workOrder, onDone, onClose }) {
  const isReassign = workOrder.status !== 'OPEN';
  const [technicians, setTechnicians] = useState([]);
  const [technicianId, setTechnicianId] = useState('');
  const [reason, setReason] = useState('');
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [conflict, setConflict] = useState(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    listTechnicians().then(setTechnicians).catch((err) => setFormError(errorMessage(err)));
  }, []);

  const send = async (confirmPausePm) => {
    const clientErrors = {};
    if (!technicianId) clientErrors.technicianId = tr.faults.technicianRequired;
    if (needsReason('assign', workOrder.status) && !reason.trim()) clientErrors.reason = tr.faults.reasonRequired;
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    setSaving(true);
    setFormError('');
    try {
      const saved = await assignWorkOrder(workOrder.id, {
        technicianId: Number(technicianId),
        reason: reason.trim() || null,
        version: workOrder.version,
        confirmPausePm,
      });
      onDone(saved, isReassign ? tr.faults.reassigned : tr.faults.assigned);
    } catch (err) {
      const data = err.response?.data;
      if (data?.code === 'PM_CONFLICT') {
        setConflict(data.details);
      } else {
        const serverErrors = fieldErrorMessages(err);
        setErrors(serverErrors);
        if (Object.keys(serverErrors).length === 0) setFormError(errorMessage(err));
        setConflict(null);
      }
      setSaving(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    send(false);
  };

  if (conflict) {
    return (
      <Modal title={tr.faults.pmConflictTitle} onClose={onClose}>
        <Alert>{formError}</Alert>
        <p>{tr.faults.pmConflictText(conflict.equipmentCode, conflict.equipmentName, conflict.workOrderId)}</p>
        <div className="form-actions">
          <button type="button" className="btn btn-secondary" onClick={() => setConflict(null)} disabled={saving}>
            {tr.common.cancel}
          </button>
          <button type="button" className="btn btn-danger" onClick={() => send(true)} disabled={saving}>
            {tr.faults.pmConflictConfirm}
          </button>
        </div>
      </Modal>
    );
  }

  return (
    <Modal title={`${isReassign ? tr.faults.reassign : tr.faults.assign} – #${workOrder.id}`} onClose={onClose}>
      <form onSubmit={handleSubmit} noValidate>
        <Alert>{formError}</Alert>
        <p><strong>{workOrder.equipmentCode}</strong> {workOrder.title}</p>

        <fieldset className={`choice-group stacked ${errors.technicianId ? 'has-error' : ''}`}>
          <legend>{tr.faults.chooseTechnician}</legend>
          {technicians.map((t) => (
            <label key={t.id} className="choice">
              <input type="radio" name="technician" value={t.id} checked={String(t.id) === technicianId}
                     onChange={(e) => setTechnicianId(e.target.value)} />
              <span className="tech-option">
                <span>
                  {t.fullName} {t.id === workOrder.technicianId && tr.faults.currentTechnician}
                </span>
                <span className="muted">{tr.specialties[t.specialty]} · {tr.faults.openCount(t.openWorkOrderCount)}</span>
              </span>
            </label>
          ))}
          {errors.technicianId && <span className="field-error">{errors.technicianId}</span>}
        </fieldset>

        {isReassign && (
          <FormField id="reason" label={tr.faults.reason} error={errors.reason}>
            <textarea id="reason" rows={2} maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} />
          </FormField>
        )}

        <div className="form-actions">
          <button type="button" className="btn btn-secondary" onClick={onClose} disabled={saving}>
            {tr.common.cancel}
          </button>
          <button type="submit" className="btn btn-primary" disabled={saving}>
            {isReassign ? tr.faults.reassign : tr.faults.assign}
          </button>
        </div>
      </form>
    </Modal>
  );
}
