// Ranking is a convenience, never an eligibility restriction.
const normalize = v => String(v ?? '').toLowerCase().normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd').trim();
const types = {
  'guitar acoustic': 'Guitar Acoustic',
  'guitar classic': 'Guitar Classic',
  'guitar dien': 'Guitar điện',
  'guitar bass': 'Guitar Bass',
  'smart guitar': 'Smart Guitar',
  'piano dien': 'Piano điện',
  'piano co': 'Piano cơ',
  'grand piano': 'Grand Piano',
  'keyboard': 'Organ / Keyboard',
  'synthesizer': 'Synthesizer',
  'trong dien': 'Trống điện',
  'trong co': 'Trống cơ',
  'cajon': 'Cajon',
  'snare': 'Snare',
  'bo go': 'Bộ gõ',
  'drum pad': 'Drum Pad',
  'violin': 'Violin',
  'violin dien': 'Violin điện',
  'cello': 'Cello',
  'ukulele': 'Ukulele',
  'saxophone': 'Saxophone',
  'harmonica': 'Harmonica',
  'trumpet': 'Trumpet',
  'trombone': 'Trombone',
  'flute': 'Flute',
  'recorder': 'Recorder',
  'sao': 'Sáo',
  'ampli guitar': 'Ampli Guitar',
  'ampli bass': 'Ampli Bass',
  'ampli acoustic': 'Ampli Acoustic',
  'ampli keyboard': 'Ampli Keyboard',
  'microphone': 'Microphone',
  'tai nghe': 'Tai nghe',
  'audio interface': 'Audio Interface',
  'loa kiem am': 'Loa kiểm âm',
  'mixer': 'Mixer',
  'midi controller': 'MIDI Controller',
  'dan toc': 'Nhạc cụ dân tộc',
  'day guitar': 'Dây guitar',
  'phu kien': 'Phụ kiện'
};
export function groupLabel(p) {
  const key = p.instrumentType || String(p.comparisonGroup || '').split(':')[1];
  return types[key] || p.categoryName || 'Chưa xác định dòng';
}
export function rankCompareCandidates(product, candidates) {
  const unique = new Map();
  for (const p of candidates) {
    if (p?.id == null || String(p.id) === String(product.id) || p.active === false) continue;
    unique.set(String(p.id), p);
  }
  const rank = p => [
    product.comparisonGroup && p.comparisonGroup === product.comparisonGroup ? 0 : 1,
    Number(p.stock) > 0 ? 0 : 1,
    p.price != null && product.price != null ? Math.abs(Number(p.price) - Number(product.price)) : Infinity,
    Number(p.id)
  ];
  return [...unique.values()].sort((a, b) => {
    const x = rank(a),
      y = rank(b);
    for (let i = 0; i < x.length; i++) if (x[i] !== y[i]) return x[i] < y[i] ? -1 : 1;
    return 0;
  });
}
export function matchingCandidates(candidates, selected, query) {
  const excluded = new Set(selected.map(p => String(p.id)));
  const terms = normalize(query).split(/\s+/).filter(Boolean);
  return candidates.filter(p => !excluded.has(String(p.id)) && terms.every(t => normalize([p.name, p.skuCode, p.brandName, p.categoryName, groupLabel(p)].join(' ')).includes(t)));
}
export const unknown = v => v == null || ['', '—', 'chua co thong tin', 'khong ro', 'n/a', 'null', 'chua co danh gia', 'chua xac dinh dong'].includes(normalize(v));
export function hasKnownDifference(values) {
  return new Set(values.filter(v => !unknown(v)).map(normalize)).size > 1;
}
export function showComparisonRow(values, {
  differentOnly = false,
  comparableOnly = false,
  hideEmpty = false
} = {}) {
  const known = values.filter(v => !unknown(v));
  return (!differentOnly || hasKnownDifference(values)) && (!comparableOnly || known.length === values.length && known.length >= 2) && (!hideEmpty || known.length > 0);
}
