import { tr } from '../i18n/tr';

// Main menu. Each role sees only its own entries (SRS Section 4).
export const ALL_ROLES = ['OPERATOR', 'TECHNICIAN', 'SUPERVISOR'];

export const menuItems = [
  { path: '/', label: tr.menu.home, roles: ALL_ROLES },
  { path: '/equipment', label: tr.menu.equipment, roles: ALL_ROLES },
  { path: '/faults/new', label: tr.menu.reportFault, roles: ALL_ROLES },
  { path: '/my-reports', label: tr.menu.myReports, roles: ['OPERATOR'] },
  { path: '/review', label: tr.menu.reviewQueue, roles: ['SUPERVISOR'] },
  { path: '/my-work-orders', label: tr.menu.myWorkOrders, roles: ['TECHNICIAN'] },
  { path: '/work-orders', label: tr.menu.workOrders, roles: ['SUPERVISOR'] },
  { path: '/postponed', label: tr.menu.postponed, roles: ALL_ROLES },
  { path: '/notifications', label: tr.menu.notifications, roles: ALL_ROLES },
  { path: '/users', label: tr.menu.users, roles: ['SUPERVISOR'] },
];

export function menuFor(role) {
  return menuItems.filter((item) => item.roles.includes(role));
}
