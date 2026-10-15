export const normalize = s => String(s ?? '').toLowerCase().normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd').replace(/[^a-z0-9]+/g, ' ').trim();
export function distance(a, b) {
  const d = Array.from({
    length: a.length + 1
  }, () => Array(b.length + 1).fill(0));
  for (let i = 0; i <= a.length; i++) d[i][0] = i;
  for (let j = 0; j <= b.length; j++) d[0][j] = j;
  for (let i = 1; i <= a.length; i++) for (let j = 1; j <= b.length; j++) {
    d[i][j] = Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
    if (i > 1 && j > 1 && a[i - 1] === b[j - 2] && a[i - 2] === b[j - 1]) d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
  }
  return d[a.length][b.length];
}
export function correction(q, names) {
  const words = normalize(q).split(' ');
  let changed = false;
  const result = words.map(w => {
    if (w.length < 4) return w;
    const candidates = [...new Set(names.flatMap(n => normalize(n).split(' ')))];
    if (candidates.includes(w)) return w;
    const matches = candidates.filter(n => distance(w, n) === 1);
    if (matches.length !== 1) return w;
    changed = true;
    return matches[0];
  });
  return changed ? result.join(' ') : '';
}
export function remember(history, q) {
  const term = q.trim().slice(0, 120);
  return term ? [term, ...history.filter(v => normalize(v) !== normalize(term))].slice(0, 8) : history;
}
