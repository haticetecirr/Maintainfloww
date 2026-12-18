import { useState } from 'react';
import { changeStatus, saveWorkRecord } from '../../api/workOrders';
import { errorMessage, fieldErrorMessages } from '../../api/errors';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import { emptyPart, recordFromDetail, toRecordRequest, validateRecord } from './workOrderUtils';

// FR-20 and FR-21: the assigned technician records findings, actions, parts and a completion note.
// "Taslağı kaydet" saves at any time; "İşi tamamla" saves and completes when the work is In Progress.
export default function WorkRecordForm({ workOrder, workRecord, onSaved, onCompleted }) {
  const [record, setRecord] = useState(() => recordFromDetail(workRecord));
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [success, setSuccess] = useState('');
  const [busy, setBusy] = useState(false);

  const canComplete = workOrder.status === 'IN_PROGRESS';

  const set = (field) => (e) => {
    const value = e.target.type === 'checkbox' ? e.target.checked : e.target.value;
    setRecord((r) => ({ ...r, [field]: value, ...(field === 'noPartsUsed' && value ? { parts: [] } : {}) }));
  };

  const setPart = (index, field) => (e) => {
    const value = e.target.value;
    setRecord((r) => ({ ...r, parts: r.parts.map((p, i) => (i === index ? { ...p, [field]: value } : p)) }));
  };

  const addPart = () => setRecord((r) => ({ ...r, noPartsUsed: false, parts: [...r.parts, emptyPart()] }));
  const removePart = (index) => setRecord((r) => ({ ...r, parts: r.parts.filter((_, i) => i !== index) }));

  const submit = async (complete) => {
    const clientErrors = validateRecord(record, complete);
    setErrors(clientErrors);
    setSuccess('');
    if (Object.keys(clientErrors).length > 0) return;
    setBusy(true);
    try {
      const detail = await saveWorkRecord(workOrder.id, toRecordRequest(record, workOrder.version));
      if (complete) {
        await changeStatus(workOrder.id, 'complete', { version: detail.workOrder.version });
        onCompleted();
      } else {
        setFormError('');
        setSuccess(tr.workOrders.draftSaved);
        onSaved(detail);
      }
    } catch (err) {
      const serverErrors = fieldErrorMessages(err);
      const partsError = Object.keys(serverErrors).some((k) => k.startsWith('parts'));
      setErrors({ ...serverErrors, ...(partsError ? { parts: serverErrors.parts ?? tr.workOrders.partInvalid } : {}) });
      setFormError(Object.keys(serverErrors).length > 0 ? '' : errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <form className="card work-record" noValidate onSubmit={(e) => { e.preventDefault(); submit(false); }}>
      <h2>{tr.workOrders.workRecord}</h2>
      <p className="muted">{tr.workOrders.recordHint}</p>
      <Alert>{formError}</Alert>
      <Alert type="success">{success}</Alert>

      <FormField id="findings" label={tr.workOrders.findings} error={errors.findings} hint={tr.workOrders.findingsHint}>
        <textarea id="findings" rows={3} maxLength={4000} value={record.findings} onChange={set('findings')} />
      </FormField>
      <FormField id="actionsTaken" label={tr.workOrders.actionsTaken} error={errors.actionsTaken}>
        <textarea id="actionsTaken" rows={3} maxLength={4000} value={record.actionsTaken} onChange={set('actionsTaken')} />
      </FormField>

      <fieldset className="parts">
        <legend>{tr.workOrders.parts}</legend>
        {record.parts.map((p, i) => (
          <div key={i} className="part-row">
            <input aria-label={`${tr.workOrders.partName} ${i + 1}`} placeholder={tr.workOrders.partName}
                   maxLength={100} value={p.name} onChange={setPart(i, 'name')} />
            <input aria-label={`${tr.workOrders.partCode} ${i + 1}`} placeholder={tr.workOrders.partCode}
                   maxLength={50} value={p.code} onChange={setPart(i, 'code')} />
            <input aria-label={`${tr.workOrders.quantity} ${i + 1}`} placeholder={tr.workOrders.quantity}
                   inputMode="decimal" value={p.quantity} onChange={setPart(i, 'quantity')} />
            <input aria-label={`${tr.workOrders.unit} ${i + 1}`} placeholder={tr.workOrders.unit}
                   maxLength={20} value={p.unit} onChange={setPart(i, 'unit')} />
            <button type="button" className="btn btn-small btn-secondary" onClick={() => removePart(i)}>
              {tr.workOrders.removePart}
            </button>
          </div>
        ))}
        <div className="parts-actions">
          <button type="button" className="btn btn-small" onClick={addPart}>{tr.workOrders.addPart}</button>
          <label className="checkbox">
            <input type="checkbox" checked={record.noPartsUsed} onChange={set('noPartsUsed')} />
            {tr.workOrders.noPartsUsed}
          </label>
        </div>
        {errors.parts && <span className="field-error">{errors.parts}</span>}
      </fieldset>

      <FormField id="completionNote" label={tr.workOrders.completionNote} error={errors.completionNote}>
        <textarea id="completionNote" rows={2} maxLength={4000} value={record.completionNote}
                  onChange={set('completionNote')} />
      </FormField>

      <div className="form-actions">
        <button type="submit" className="btn btn-secondary" disabled={busy}>{tr.workOrders.saveDraft}</button>
        {canComplete && (
          <button type="button" className="btn btn-primary" disabled={busy} onClick={() => submit(true)}>
            {tr.workOrders.complete}
          </button>
        )}
      </div>
    </form>
  );
}
