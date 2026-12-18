import { useState } from 'react';
import { createEquipment, updateEquipment } from '../../api/equipment';
import { errorMessage, fieldErrorMessages } from '../../api/errors';
import { tr } from '../../i18n/tr';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import Modal from '../../components/Modal';
import { CATEGORIES, CRITICALITIES } from './equipmentUtils';

// Client-side checks give quick feedback; the backend validates again (NFR-4).
function validate(form) {
  const errors = {};
  if (!form.code.trim()) errors.code = tr.fieldErrors.NotBlank;
  else if (!/^[A-Za-z0-9-]{2,30}$/.test(form.code.trim())) errors.code = tr.equipment.codeHint;
  if (form.name.trim().length < 2) errors.name = tr.fieldErrors.NotBlank;
  if (!form.category) errors.category = tr.fieldErrors.NotNull;
  if (!form.location.trim()) errors.location = tr.fieldErrors.NotBlank;
  const interval = Number(form.maintenanceIntervalDays);
  if (!Number.isInteger(interval) || interval <= 0) errors.maintenanceIntervalDays = tr.fieldErrors.Positive;
  if (form.lastMaintenanceDate && form.nextMaintenanceDate && form.nextMaintenanceDate <= form.lastMaintenanceDate) {
    errors.nextMaintenanceDate = tr.fieldErrors.BeforeLast;
  }
  return errors;
}

const emptyToNull = (v) => (v && v.trim() ? v.trim() : null);

// Create or edit equipment (FR-3). The status is not in the form: the system sets it (FR-28).
export default function EquipmentFormDialog({ equipment, onSaved, onClose }) {
  const isNew = !equipment;
  const [form, setForm] = useState({
    code: equipment?.code ?? '',
    name: equipment?.name ?? '',
    category: equipment?.category ?? '',
    location: equipment?.location ?? '',
    brand: equipment?.brand ?? '',
    model: equipment?.model ?? '',
    serialNumber: equipment?.serialNumber ?? '',
    criticality: equipment?.criticality ?? 'NORMAL',
    maintenanceIntervalDays: equipment?.maintenanceIntervalDays?.toString() ?? '',
    lastMaintenanceDate: equipment?.lastMaintenanceDate ?? '',
    nextMaintenanceDate: equipment?.nextMaintenanceDate ?? '',
  });
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFormError('');
    const clientErrors = validate(form);
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    const body = {
      code: form.code.trim().toUpperCase(),
      name: form.name.trim(),
      category: form.category,
      location: form.location.trim(),
      brand: emptyToNull(form.brand),
      model: emptyToNull(form.model),
      serialNumber: emptyToNull(form.serialNumber),
      criticality: form.criticality,
      maintenanceIntervalDays: Number(form.maintenanceIntervalDays),
      lastMaintenanceDate: form.lastMaintenanceDate || null,
      nextMaintenanceDate: form.nextMaintenanceDate || null,
    };
    setSaving(true);
    try {
      const saved = isNew ? await createEquipment(body) : await updateEquipment(equipment.id, body);
      onSaved(saved, isNew);
    } catch (err) {
      const serverErrors = fieldErrorMessages(err);
      setErrors(serverErrors);
      if (Object.keys(serverErrors).length === 0) setFormError(errorMessage(err));
      setSaving(false);
    }
  };

  const text = (field, label, hint) => (
    <FormField id={field} label={label} error={errors[field]} hint={hint}>
      <input id={field} value={form[field]} onChange={set(field)} />
    </FormField>
  );

  return (
    <Modal title={isNew ? tr.equipment.createTitle : tr.equipment.editTitle} onClose={onClose}>
      <form onSubmit={handleSubmit} noValidate>
        <Alert>{formError}</Alert>

        <FormField id="code" label={tr.equipment.code} error={errors.code} hint={tr.equipment.codeHint}>
          <input id="code" autoCapitalize="characters" value={form.code} onChange={set('code')} />
        </FormField>
        {text('name', tr.equipment.name)}

        <FormField id="category" label={tr.equipment.category} error={errors.category}>
          <select id="category" value={form.category} onChange={set('category')}>
            <option value="">—</option>
            {CATEGORIES.map((c) => (
              <option key={c} value={c}>{tr.categories[c]}</option>
            ))}
          </select>
        </FormField>

        {text('location', tr.equipment.location)}
        {text('brand', tr.equipment.brand)}
        {text('model', tr.equipment.model)}
        {text('serialNumber', tr.equipment.serialNumber)}

        <FormField id="criticality" label={tr.equipment.criticality} error={errors.criticality}>
          <select id="criticality" value={form.criticality} onChange={set('criticality')}>
            {CRITICALITIES.map((c) => (
              <option key={c} value={c}>{tr.criticality[c]}</option>
            ))}
          </select>
        </FormField>

        <FormField id="maintenanceIntervalDays" label={tr.equipment.interval} error={errors.maintenanceIntervalDays}>
          <input id="maintenanceIntervalDays" type="number" min="1" inputMode="numeric"
                 value={form.maintenanceIntervalDays} onChange={set('maintenanceIntervalDays')} />
        </FormField>
        <FormField id="lastMaintenanceDate" label={tr.equipment.lastMaintenance} error={errors.lastMaintenanceDate}>
          <input id="lastMaintenanceDate" type="date" value={form.lastMaintenanceDate}
                 onChange={set('lastMaintenanceDate')} />
        </FormField>
        <FormField id="nextMaintenanceDate" label={tr.equipment.nextMaintenance} error={errors.nextMaintenanceDate}
                   hint={tr.equipment.nextHint}>
          <input id="nextMaintenanceDate" type="date" value={form.nextMaintenanceDate}
                 onChange={set('nextMaintenanceDate')} />
        </FormField>

        <p className="field-hint">{tr.equipment.statusHint}</p>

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
