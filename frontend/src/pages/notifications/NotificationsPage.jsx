import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { errorMessage } from '../../api/errors';
import { listNotifications, markAllNotificationsRead, markNotificationRead } from '../../api/notifications';
import { tr } from '../../i18n/tr';
import { formatDateTime } from '../../utils/format';
import Alert from '../../components/Alert';
import Badge from '../../components/Badge';
import { notifyNotificationsChanged } from '../../components/NotificationBell';

// UC-13, FR-29: the user's own notifications, newest first. Unread ones are bold, Urgent ones are
// highlighted in red. Opening one marks it as read and shows the work order page.
export default function NotificationsPage() {
  const navigate = useNavigate();
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    listNotifications()
      .then(setItems)
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  const open = async (n) => {
    if (!n.read) {
      try {
        await markNotificationRead(n.id);
        notifyNotificationsChanged();
      } catch {
        // Opening the work order matters more than the read mark.
      }
    }
    navigate(`/work-orders/${n.workOrderId}`);
  };

  const readAll = async () => {
    try {
      await markAllNotificationsRead();
      setItems((list) => list.map((n) => ({ ...n, read: true })));
      notifyNotificationsChanged();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  const unread = items.filter((n) => !n.read).length;

  return (
    <section className="narrow">
      <div className="page-header">
        <h1>{tr.notifications.title}</h1>
        {unread > 0 && (
          <button type="button" className="btn btn-secondary" onClick={readAll}>
            {tr.notifications.markAllRead}
          </button>
        )}
      </div>
      <p className="muted">{tr.notifications.unreadSummary(unread)}</p>
      <Alert>{error}</Alert>

      {loading ? (
        <p>{tr.common.loading}</p>
      ) : items.length === 0 ? (
        <p className="muted">{tr.notifications.empty}</p>
      ) : (
        <ul className="notification-list">
          {items.map((n) => (
            <li key={n.id}>
              <button type="button" onClick={() => open(n)}
                      className={`card notification ${n.read ? '' : 'unread'} ${n.urgent ? 'urgent' : ''}`}>
                <span className="badge-row">
                  {!n.read && <Badge tone="blue">{tr.notifications.new}</Badge>}
                  {n.urgent && <Badge tone="red">{tr.priorities.URGENT}</Badge>}
                  <span className="muted">{formatDateTime(n.createdAt)}</span>
                </span>
                <strong>{tr.notifications.types[n.type] ?? n.type}</strong>
                <span>
                  #{n.workOrderId} · {n.equipmentCode} {n.equipmentName}
                  {' – '}
                  {n.workOrderType === 'FAULT' ? n.title : tr.workOrderTypes.PLANNED}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
