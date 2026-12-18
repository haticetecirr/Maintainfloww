import { screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as dashboardApi from '../api/dashboard';
import * as notificationApi from '../api/notifications';
import { tr } from '../i18n/tr';
import { dashboardData } from './maintenanceFixtures';
import { apiError, operator, renderApp, supervisor, technician } from './utils';

vi.mock('../api/dashboard');
vi.mock('../api/notifications');

describe('Dashboard on the home page (FR-30, FR-31)', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    dashboardApi.getDashboard.mockResolvedValue(dashboardData());
    notificationApi.getUnreadCount.mockResolvedValue(0);
  });

  it('shows every figure of FR-30 with the ones that need attention in red', async () => {
    renderApp('/', supervisor);
    const open = await screen.findByTestId('stat-open');
    expect(within(open).getByText('18')).toBeInTheDocument();
    expect(within(open).getByText(tr.dashboard.openWorkOrders)).toBeInTheDocument();
    expect(screen.getByTestId('stat-overdue')).toHaveClass('stat-alert');
    expect(within(screen.getByTestId('stat-overdue')).getByText('2')).toBeInTheDocument();
    expect(screen.getByTestId('stat-outOfOrder')).toHaveClass('stat-alert');
    expect(screen.getByTestId('stat-pmOverdue')).toHaveClass('stat-alert');
    // Nothing on hold: the tile is not red.
    expect(screen.getByTestId('stat-onHold')).not.toHaveClass('stat-alert');
    expect(screen.getByText(tr.dashboard.noOnHold)).toBeInTheDocument();
  });

  it('lists equipment and work orders with links', async () => {
    renderApp('/', operator);
    const pressLink = await screen.findByRole('link', { name: /PRS-01 Hidrolik Pres 1/ });
    expect(pressLink).toHaveAttribute('href', '/equipment/2');
    expect(screen.getByText(tr.equipment.faultCount(3))).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /#41 KRB-05/ })).toHaveAttribute('href', '/work-orders/41');
    expect(screen.getByRole('link', { name: /#42 CNC-08/ })).toBeInTheDocument();
    expect(screen.getByText(tr.dashboard.plannedOn('21.12.2026'))).toBeInTheDocument();
    expect(screen.getByText(tr.dashboard.reopenCount(1))).toBeInTheDocument();
  });

  it('shows open work orders per technician, including technicians with none', async () => {
    renderApp('/', technician);
    const cell = await screen.findByText('Selin Kaplan');
    const row = cell.closest('tr');
    expect(within(row).getByText('0')).toBeInTheDocument();
    expect(within(row).getByText(tr.specialties.ELECTRICAL)).toBeInTheDocument();
  });

  it('keeps the welcome text and shortcuts above the dashboard', async () => {
    renderApp('/', supervisor);
    expect(await screen.findByText(`${tr.home.welcome}, ${supervisor.fullName}`)).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: tr.dashboard.title })).toBeInTheDocument();
  });

  it('shows an error when the dashboard cannot be loaded', async () => {
    dashboardApi.getDashboard.mockRejectedValue(apiError(500, 'INTERNAL_ERROR'));
    renderApp('/', supervisor);
    expect(await screen.findByText(tr.errors.INTERNAL_ERROR)).toBeInTheDocument();
  });
});
