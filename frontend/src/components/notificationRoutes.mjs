const ADMIN_TABS = ['orders', 'shipments', 'cases', 'inventory', 'overview'];
const STAFF_TABS = ['orders', 'shipments', 'cases', 'chat', 'overview'];

export function employeeNotificationPath(role, note) {
  const root = role === 'ADMIN' ? '/admin' : '/staff';
  const allowed = role === 'ADMIN' ? ADMIN_TABS : STAFF_TABS;
  const tab = allowed.includes(note.target_tab) ? note.target_tab : note.order_id ? 'orders' : 'overview';
  const params = new URLSearchParams({ tab });
  if (note.target_id) params.set('id', String(note.target_id));
  if (tab === 'orders' && note.order_id) params.set('id', String(note.order_id));
  return `${root}?${params}`;
}
