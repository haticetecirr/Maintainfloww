import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getUnreadCount } from '../api/notifications';
import { tr } from '../i18n/tr';

/** How often the unread count is refreshed (SDD Section 2.4). */
export const POLL_MS = 30_000;

/** Pages fire this event after marking notifications as read, so the count updates at once. */
export const NOTIFICATIONS_CHANGED = 'notifications-changed';

export function notifyNotificationsChanged() {
  window.dispatchEvent(new Event(NOTIFICATIONS_CHANGED));
}

// Link to the notifications page with the unread count (FR-29). The count is polled; a failed
// request keeps the last value, because the count is only a hint.
export default function NotificationBell() {
  const [count, setCount] = useState(0);

  const refresh = useCallback(() => {
    getUnreadCount()
      .then((value) => setCount(Number(value) || 0))
      .catch(() => {});
  }, []);

  useEffect(() => {
    refresh();
    const timer = setInterval(refresh, POLL_MS);
    window.addEventListener(NOTIFICATIONS_CHANGED, refresh);
    return () => {
      clearInterval(timer);
      window.removeEventListener(NOTIFICATIONS_CHANGED, refresh);
    };
  }, [refresh]);

  return (
    <Link to="/notifications" className="bell" aria-label={tr.notifications.bellLabel(count)}>
      <span aria-hidden="true">🔔</span>
      {count > 0 && <span className="bell-count">{count > 99 ? '99+' : count}</span>}
    </Link>
  );
}
