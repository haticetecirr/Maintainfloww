import { act, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as notificationApi from '../api/notifications';
import * as workOrderApi from '../api/workOrders';
import { POLL_MS } from '../components/NotificationBell';
import { tr } from '../i18n/tr';
import { notification } from './maintenanceFixtures';
import { detail, history, workOrder } from './workOrderFixtures';
import { operator, renderApp, supervisor, technician } from './utils';

vi.mock('../api/notifications');
vi.mock('../api/workOrders');
vi.mock('../api/dashboard', () => ({ getDashboard: vi.fn(() => new Promise(() => {})) }));

const urgentFault = notification();
const completed = notification({ id: 2, type: 'COMPLETED', urgent: false, read: true, workOrderId: 31,
  title: 'Bant motoru ısınıyor', equipmentCode: 'KNV-02', equipmentName: 'Konveyör Hattı 2' });
const pm = notification({ id: 3, type: 'PM_CREATED', urgent: false, workOrderId: 42, workOrderType: 'PLANNED',
  title: null, equipmentCode: 'CNC-08', equipmentName: 'CNC Torna 8' });

describe('Notifications (FR-29)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    notificationApi.listNotifications.mockResolvedValue([urgentFault, completed, pm]);
    notificationApi.getUnreadCount.mockResolvedValue(2);
    notificationApi.markNotificationRead.mockResolvedValue({ ...urgentFault, read: true });
    notificationApi.markAllNotificationsRead.mockResolvedValue({ updated: 2 });
    workOrderApi.getWorkOrder.mockResolvedValue(detail(workOrder({ id: 21 })));
    workOrderApi.getHistory.mockResolvedValue(history);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('lists the notifications in Turkish with unread and urgent ones highlighted', async () => {
    renderApp('/notifications', supervisor);
    const first = (await screen.findByText(tr.notifications.types.NEW_FAULT)).closest('button');
    expect(first).toHaveClass('unread', 'urgent');
    expect(first).toHaveTextContent('#21 · PRS-01 Hidrolik Pres 1 – Koç inmiyor');
    expect(first).toHaveTextContent(tr.notifications.new);
    expect(first).toHaveTextContent(tr.priorities.URGENT);
    expect(screen.getByText(tr.notifications.types.COMPLETED).closest('button')).not.toHaveClass('unread');
    expect(screen.getByText(tr.notifications.types.PM_CREATED).closest('button'))
      .toHaveTextContent(`CNC-08 CNC Torna 8 – ${tr.workOrderTypes.PLANNED}`);
    expect(screen.getByText(tr.notifications.unreadSummary(2))).toBeInTheDocument();
  });

  it('opening a notification marks it as read and shows the work order', async () => {
    renderApp('/notifications', supervisor);
    await userEvent.click(await screen.findByText(tr.notifications.types.NEW_FAULT));
    expect(notificationApi.markNotificationRead).toHaveBeenCalledWith(1);
    expect(await screen.findByRole('heading', { name: tr.workOrders.detailTitle(21) })).toBeInTheDocument();
  });

  it('an already read notification is opened without another request', async () => {
    renderApp('/notifications', supervisor);
    await userEvent.click(await screen.findByText(tr.notifications.types.COMPLETED));
    expect(notificationApi.markNotificationRead).not.toHaveBeenCalled();
  });

  it('"Tümünü okundu say" marks all as read', async () => {
    renderApp('/notifications', technician);
    await userEvent.click(await screen.findByRole('button', { name: tr.notifications.markAllRead }));
    expect(notificationApi.markAllNotificationsRead).toHaveBeenCalled();
    expect(await screen.findByText(tr.notifications.unreadSummary(0))).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: tr.notifications.markAllRead })).not.toBeInTheDocument();
  });

  it('shows an empty message', async () => {
    notificationApi.listNotifications.mockResolvedValue([]);
    renderApp('/notifications', operator);
    expect(await screen.findByText(tr.notifications.empty)).toBeInTheDocument();
  });

  it('the bell in the top bar shows the unread count and polls it every 30 seconds', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    renderApp('/notifications', operator);
    const bell = await screen.findByRole('link', { name: tr.notifications.bellLabel(2) });
    expect(bell).toHaveTextContent('2');
    expect(bell).toHaveAttribute('href', '/notifications');

    notificationApi.getUnreadCount.mockResolvedValue(5);
    await act(async () => {
      await vi.advanceTimersByTimeAsync(POLL_MS);
    });
    expect(await screen.findByRole('link', { name: tr.notifications.bellLabel(5) })).toHaveTextContent('5');
  });

  it('the bell has no number when everything is read', async () => {
    notificationApi.getUnreadCount.mockResolvedValue(0);
    renderApp('/notifications', operator);
    await screen.findByText(tr.notifications.types.NEW_FAULT);
    expect(notificationApi.getUnreadCount).toHaveBeenCalled();
    const bell = document.querySelector('.bell');
    expect(bell).toHaveAccessibleName(tr.notifications.bellLabel(0));
    expect(bell).not.toHaveTextContent(/\d/);
  });
});
