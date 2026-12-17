import { tr } from '../i18n/tr';
import Modal from './Modal';

// One tap plus a confirmation for important actions (NFR-7).
export default function ConfirmDialog({ title, message, confirmLabel, onConfirm, onCancel, busy }) {
  return (
    <Modal title={title} onClose={onCancel}>
      <p>{message}</p>
      <div className="form-actions">
        <button type="button" className="btn btn-secondary" onClick={onCancel} disabled={busy}>
          {tr.common.cancel}
        </button>
        <button type="button" className="btn btn-danger" onClick={onConfirm} disabled={busy}>
          {confirmLabel ?? tr.common.confirm}
        </button>
      </div>
    </Modal>
  );
}
