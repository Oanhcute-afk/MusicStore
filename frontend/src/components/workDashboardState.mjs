const SOON_MINUTES = 120;
export function duration(v) {
    const n = Math.abs(Number(v)), h = Math.floor(n / 60), m = n % 60;
    return `${h ? `${h} giờ ` : ''}${m} phút`.trim();
}
export function filterWorkTasks(items, filter) {
    return items.filter(t => filter === 'all' || (filter === 'soon' ? t.remaining_minutes >= 0 && t.remaining_minutes <= SOON_MINUTES : t.remaining_minutes < 0));
}
export function workDeadlineClass(minutes) {
    return minutes < 0 ? 'overdue' : minutes <= SOON_MINUTES ? 'soon' : 'on-time';
}
