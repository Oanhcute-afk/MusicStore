export function adminAlertCount(key, alerts) {
    return key === 'orders' ? Number(alerts?.pending) || 0 : key === 'cases' ? Number(alerts?.newComplaints) || 0 : 0;
}
