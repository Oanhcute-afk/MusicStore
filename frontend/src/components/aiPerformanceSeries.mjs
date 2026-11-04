export function aiPerformanceSeries(d) {
    const points = d?.hourly || [], max = Math.max(1000, ...points.map(x => Number(x.avgMs))), hour = p => new Date(p.hour.replace(' ', 'T')).getTime(), span = points.length > 1 ? Math.max(3600000, hour(points.at(-1)) - hour(points[0])) : 3600000, xy = points.map(p => [
        56 + (points.length === 1 ? 260 : (hour(p) - hour(points[0])) * 520 / span),
        185 - Number(p.avgMs) * 155 / max
    ]);
    return { points, max, xy };
}
