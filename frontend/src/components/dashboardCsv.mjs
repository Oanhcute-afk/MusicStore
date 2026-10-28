function safeCell(value) {
    let s = String(value ?? '');
    if (/^[=+\-@\t\r]/.test(s))
        s = "'" + s;
    return '"' + s.replaceAll('"', '""') + '"';
}
export function serializeDashboardCsv(rows) {
    return '\ufeff' + rows.map(r => r.map(safeCell).join(',')).join('\r\n');
}
