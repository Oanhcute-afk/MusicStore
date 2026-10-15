// Repeated URL parameters preserve commas, spaces and colons in real attribute values.
export function selectedAttributes(query) {
  const pairs = query.getAll('attr').flatMap(entry => {
    const at = entry.indexOf(':');
    return at > 0 && entry.slice(at + 1) ? [[entry.slice(0, at), entry.slice(at + 1)]] : [];
  });
  if (query.get('attributeId') && query.get('attributeValue')) pairs.push([query.get('attributeId'), query.get('attributeValue')]);
  return [...new Map(pairs.map(pair => [JSON.stringify(pair), pair])).values()];
}
export function toggleValue(query, key, value) {
  const p = new URLSearchParams(query),
    v = String(value),
    all = p.getAll(key);
  p.delete(key);
  p.delete('page');
  for (const next of all.includes(v) ? all.filter(x => x !== v) : [...all, v]) p.append(key, next);
  return p;
}
export function toggleAttribute(query, id, value) {
  const p = new URLSearchParams(query),
    pairs = selectedAttributes(p);
  p.delete('attributeId');
  p.delete('attributeValue');
  p.delete('attr');
  for (const [key, val] of pairs) p.append('attr', `${key}:${val}`);
  return toggleValue(p, 'attr', `${id}:${value}`);
}
export function clearAdvanced(query) {
  const p = new URLSearchParams(query);
  for (const key of ['brandId', 'instrumentType', 'attributeId', 'attributeValue', 'attr', 'page']) p.delete(key);
  return p;
}
export function changeCategory(query, category) {
  const p = new URLSearchParams(query);
  if ((p.get('categoryId') || '') === String(category || '')) return p;
  for (const key of [
    'categoryId',
    'brandId',
    'instrumentType',
    'attributeId',
    'attributeValue',
    'attr',
    'color',
    'material',
    'origin',
    'page'
  ]) p.delete(key);
  if (category) p.set('categoryId', String(category));
  return p;
}
