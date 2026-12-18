import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { listEquipment } from '../../api/equipment';
import { errorMessage, fieldErrorMessages } from '../../api/errors';
import { listWorkOrders, reportFault } from '../../api/workOrders';
import { useAuth } from '../../auth/AuthContext';
import { tr } from '../../i18n/tr';
import { formatDateTime } from '../../utils/format';
import Alert from '../../components/Alert';
import FormField from '../../components/FormField';
import PriorityBadge from '../../components/PriorityBadge';
import WorkOrderStatusBadge from '../../components/WorkOrderStatusBadge';
import { IMPACTS, isValidPhoto, matchesEquipment } from './faultUtils';

const emptyForm = { equipmentId: '', title: '', description: '', impact: '', safetyRisk: 'false' };

// Client-side checks give quick feedback; the backend validates again (NFR-4).
function validate(form, photo) {
  const errors = {};
  if (!form.equipmentId) errors.equipmentId = tr.fieldErrors.NotNull;
  if (form.title.trim().length < 3) errors.title = tr.fieldErrors.NotBlank;
  if (!form.description.trim()) errors.description = tr.fieldErrors.NotBlank;
  if (!form.impact) errors.impact = tr.fieldErrors.NotNull;
  if (!isValidPhoto(photo)) errors.photo = tr.faults.photoInvalid;
  return errors;
}

// UC-5: report a fault in under 3 minutes (FR-7 to FR-9, NFR-8).
export default function ReportFaultPage() {
  const { hasRole } = useAuth();
  const [searchParams] = useSearchParams();
  const [equipment, setEquipment] = useState([]);
  const [search, setSearch] = useState('');
  const [form, setForm] = useState({ ...emptyForm, equipmentId: searchParams.get('equipmentId') ?? '' });
  const [photo, setPhoto] = useState(null);
  const [openFaults, setOpenFaults] = useState([]);
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState('');
  const [sending, setSending] = useState(false);
  const [created, setCreated] = useState(null);
  const [photoKey, setPhotoKey] = useState(0);

  // Only active equipment can get new reports (FR-4).
  useEffect(() => {
    listEquipment({ active: true })
      .then(setEquipment)
      .catch((err) => setFormError(errorMessage(err)));
  }, []);

  // FR-9: show open faults on the chosen machine before the report is sent.
  useEffect(() => {
    if (!form.equipmentId) {
      setOpenFaults([]);
      return undefined;
    }
    let ignore = false;
    listWorkOrders({ equipmentId: form.equipmentId, type: 'FAULT', active: true })
      .then((data) => !ignore && setOpenFaults(data))
      .catch(() => !ignore && setOpenFaults([]));
    return () => {
      ignore = true;
    };
  }, [form.equipmentId]);

  const matches = useMemo(() => {
    const list = search.trim() ? equipment.filter((e) => matchesEquipment(e, search)) : equipment;
    // Keep the chosen machine in the list even if it does not match the search text.
    const chosen = equipment.find((e) => String(e.id) === String(form.equipmentId));
    return chosen && !list.includes(chosen) ? [chosen, ...list] : list;
  }, [equipment, search, form.equipmentId]);

  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  // Typing an exact code such as "cnc-01" selects that machine at once (NFR-8).
  useEffect(() => {
    const text = search.trim().toLowerCase();
    const exact = text && equipment.find((eq) => eq.code.toLowerCase() === text);
    if (exact) setForm((f) => ({ ...f, equipmentId: String(exact.id) }));
  }, [search, equipment]);

  const handlePhoto = (e) => {
    const file = e.target.files?.[0] ?? null;
    setPhoto(file);
    setErrors((errs) => ({ ...errs, photo: isValidPhoto(file) ? undefined : tr.faults.photoInvalid }));
  };

  const removePhoto = () => {
    setPhoto(null);
    setPhotoKey((k) => k + 1);
    setErrors((errs) => ({ ...errs, photo: undefined }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFormError('');
    const clientErrors = validate(form, photo);
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    setSending(true);
    try {
      const result = await reportFault({
        equipmentId: Number(form.equipmentId),
        title: form.title.trim(),
        description: form.description.trim(),
        impact: form.impact,
        safetyRisk: form.safetyRisk === 'true',
      }, photo);
      setCreated(result);
    } catch (err) {
      const serverErrors = fieldErrorMessages(err);
      setErrors(serverErrors);
      if (Object.keys(serverErrors).length === 0) setFormError(errorMessage(err));
    } finally {
      setSending(false);
    }
  };

  const startNew = () => {
    setCreated(null);
    setForm(emptyForm);
    setSearch('');
    removePhoto();
  };

  if (created) {
    return (
      <section className="narrow">
        <h1>{tr.faults.reportTitle}</h1>
        <Alert type="success">{tr.faults.sent(created.id)}</Alert>
        <div className="card">
          <dl className="details">
            <dt>{tr.faults.equipment}</dt>
            <dd>{created.equipmentCode} – {created.equipmentName}</dd>
            <dt>{tr.faults.title}</dt>
            <dd>{created.title}</dd>
            <dt>{tr.faults.status}</dt>
            <dd><WorkOrderStatusBadge status={created.status} /></dd>
            <dt>{tr.faults.sentPriority}</dt>
            <dd><PriorityBadge priority={created.priority} /></dd>
            <dt>{tr.faults.sentTarget}</dt>
            <dd>{formatDateTime(created.targetDate)}</dd>
          </dl>
        </div>
        <div className="form-actions">
          <button type="button" className="btn btn-secondary" onClick={startNew}>{tr.faults.newReport}</button>
          {hasRole('OPERATOR') && <Link className="btn btn-primary" to="/my-reports">{tr.faults.goMyReports}</Link>}
        </div>
      </section>
    );
  }

  return (
    <section className="narrow">
      <h1>{tr.faults.reportTitle}</h1>
      <p className="muted">{tr.faults.reportIntro}</p>

      <form onSubmit={handleSubmit} noValidate className="card">
        <Alert>{formError}</Alert>

        <FormField id="equipmentSearch" label={tr.faults.equipmentSearch}>
          <input id="equipmentSearch" type="search" autoComplete="off" value={search}
                 onChange={(e) => setSearch(e.target.value)} />
        </FormField>
        <FormField id="equipmentId" label={tr.faults.equipment} error={errors.equipmentId}>
          <select id="equipmentId" value={form.equipmentId} onChange={set('equipmentId')}>
            <option value="">{matches.length ? tr.faults.equipmentChoose : tr.faults.equipmentNoMatch}</option>
            {matches.map((e) => (
              <option key={e.id} value={e.id}>{e.code} – {e.name} ({e.location})</option>
            ))}
          </select>
        </FormField>

        {openFaults.length > 0 && (
          <div className="alert alert-warning" role="status">
            <p>{tr.faults.openOnMachine(openFaults.length)}</p>
            <ul className="compact-list">
              {openFaults.map((wo) => (
                <li key={wo.id}>
                  <strong>#{wo.id}</strong> {wo.title} <WorkOrderStatusBadge status={wo.status} />{' '}
                  <span className="muted">{formatDateTime(wo.createdAt)}</span>
                </li>
              ))}
            </ul>
          </div>
        )}

        <FormField id="title" label={tr.faults.title} error={errors.title} hint={tr.faults.titleHint}>
          <input id="title" maxLength={120} value={form.title} onChange={set('title')} />
        </FormField>
        <FormField id="description" label={tr.faults.description} error={errors.description}
                   hint={tr.faults.descriptionHint}>
          <textarea id="description" rows={4} maxLength={2000} value={form.description}
                    onChange={set('description')} />
        </FormField>

        <fieldset className={`choice-group ${errors.impact ? 'has-error' : ''}`}>
          <legend>{tr.faults.impact}</legend>
          {IMPACTS.map((impact) => (
            <label key={impact} className="choice">
              <input type="radio" name="impact" value={impact} checked={form.impact === impact}
                     onChange={set('impact')} />
              {tr.impacts[impact]}
            </label>
          ))}
          {errors.impact && <span className="field-error">{errors.impact}</span>}
        </fieldset>

        <fieldset className="choice-group">
          <legend>{tr.faults.safetyRisk}</legend>
          <label className="choice">
            <input type="radio" name="safetyRisk" value="false" checked={form.safetyRisk === 'false'}
                   onChange={set('safetyRisk')} />
            {tr.common.no}
          </label>
          <label className="choice">
            <input type="radio" name="safetyRisk" value="true" checked={form.safetyRisk === 'true'}
                   onChange={set('safetyRisk')} />
            {tr.common.yes}
          </label>
        </fieldset>

        <FormField id="photo" label={tr.faults.photo} error={errors.photo} hint={tr.faults.photoHint}>
          <input key={photoKey} id="photo" type="file" accept="image/jpeg,image/png" onChange={handlePhoto} />
        </FormField>
        {photo && (
          <button type="button" className="btn btn-small btn-secondary" onClick={removePhoto}>
            {tr.faults.removePhoto}
          </button>
        )}

        <div className="form-actions">
          <button type="submit" className="btn btn-primary btn-block" disabled={sending}>
            {sending ? tr.faults.sending : tr.faults.submit}
          </button>
        </div>
      </form>
    </section>
  );
}
