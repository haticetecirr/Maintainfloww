import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { tr } from '../i18n/tr';
import { operator, renderApp, supervisor, technician } from './utils';

const menuLinks = () =>
  within(screen.getByRole('navigation', { name: tr.layout.menu }))
    .getAllByRole('link')
    .map((a) => a.textContent);

describe('Layout and role-based menu (SRS Section 4)', () => {
  it('shows user management only to supervisors', () => {
    renderApp('/', supervisor);
    expect(menuLinks()).toContain(tr.menu.users);
    expect(menuLinks()).toContain(tr.menu.reviewQueue);
    expect(menuLinks()).not.toContain(tr.menu.myWorkOrders);
  });

  it('shows operators their reports but not admin pages', () => {
    renderApp('/', operator);
    expect(menuLinks()).toContain(tr.menu.myReports);
    expect(menuLinks()).not.toContain(tr.menu.users);
  });

  it('shows technicians their work orders', () => {
    renderApp('/', technician);
    expect(menuLinks()).toContain(tr.menu.myWorkOrders);
    expect(menuLinks()).not.toContain(tr.menu.users);
  });

  it('blocks a non-supervisor who opens /users directly', () => {
    renderApp('/users', operator);
    expect(screen.getByRole('heading', { name: tr.forbidden.title })).toBeInTheDocument();
  });

  it('logs out and returns to the login page', async () => {
    renderApp('/', supervisor);
    await userEvent.click(screen.getByRole('button', { name: tr.layout.logout }));
    expect(screen.getByRole('heading', { name: tr.login.title })).toBeInTheDocument();
    expect(localStorage.length).toBe(0);
  });
});
