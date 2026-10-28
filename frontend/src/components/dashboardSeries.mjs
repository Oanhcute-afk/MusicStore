export function dashboardSeries(d, colors) {
    const months = Object.entries(d?.monthly || {}), max = Math.max(1, ...months.map(([, v]) => Number(v))), states = (d?.statuses || []).filter(x => Number(x.count) > 0), total = states.reduce((a, x) => a + Number(x.count), 0);
    let pos = 0;
    const stops = states.map((s, i) => {
        let a = pos;
        pos += Number(s.count) / Math.max(total, 1) * 100;
        return `${colors[i % colors.length]} ${a}% ${pos}%`;
    });
    return { months, max, states, total, stops };
}
