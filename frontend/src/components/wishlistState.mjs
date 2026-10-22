export const normalizeWish = value => String(value ?? '').toLocaleLowerCase('vi-VN')
  .normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd').trim();
export function savedDrop(p) {
  if (p.savedPrice == null || p.price == null) return null;
  const before = Number(p.savedPrice), now = Number(p.price);
  return Number.isFinite(before) && Number.isFinite(now) ? Math.max(0, before - now) : null;
}
export function discountPercent(p) {
  const original = Number(p.originalPrice), now = Number(p.price);
  return original > 0 && Number.isFinite(now) ? Math.max(0, (original - now) / original * 100) : 0;
}
export function filterWishlist(items, query, sort, dropsOnly = false) {
  const terms = normalizeWish(query).split(/\s+/).filter(Boolean);
  const rows = items.filter(p => terms.every(term => normalizeWish([p.name, p.skuCode, p.instrumentType].join(' ')).includes(term))
    && (!dropsOnly || savedDrop(p) > 0));
  const date = p => Date.parse(p.savedAt || '') || 0;
  const comparators = {
    newest: (a, b) => date(b) - date(a),
    oldest: (a, b) => date(a) - date(b),
    priceAsc: (a, b) => Number(a.price) - Number(b.price),
    priceDesc: (a, b) => Number(b.price) - Number(a.price),
    discount: (a, b) => discountPercent(b) - discountPercent(a),
    drop: (a, b) => (savedDrop(b) ?? -1) - (savedDrop(a) ?? -1)
  };
  return rows.sort(comparators[sort] || comparators.newest);
}
