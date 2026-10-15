import { alternativePhotos, localReference, isReferencePhoto, exactLocalPhoto, repairKey } from './photoRepair';
import { expandedProductFor, EXPANDED_PRODUCTS } from './expandedProductContent';
// Photo references matched to real instrument models, not generated illustrations.
// Admin-provided real photos always win. SVG illustrations remain offline fallbacks.
import { PRODUCT_PHOTO_SOURCES } from './productPhotoSources';
export const DEMO_IDS = new Set(Array.from({
  length: 20
}, (_, i) => i + 1));
export function isPlaceholder(url) {
  return !url || /placehold\.co|via\.placeholder|dummyimage\.com|example\.com|^\s*$/i.test(String(url));
}
export function isDemoIllustration(url) {
  return /^\/images\/products\/(?:\d+-[\w-]+|unknown)\.svg(?:\?.*)?$/i.test(String(url || ''));
}
export function demoImage(productId, frame = 1) {
  const id = Number(productId);
  if (DEMO_IDS.has(id)) return `/images/products/${id}-${Math.min(3, Math.max(1, frame))}.svg`;
  return '/images/products/unknown.svg';
}
export function realPhotoForDemo(productId, currentName = null) {
  const photo = PRODUCT_PHOTO_SOURCES[Number(productId)];
  if (!photo) return null;
  // Guard against an Admin reusing an old seed ID for a different instrument.
  const original = photo.name.replace(/\s*\([^)]*\)\s*$/, '').toLocaleLowerCase('vi-VN');
  if (currentName && !String(currentName).toLocaleLowerCase('vi-VN').includes(original)) return null;
  return photo.url;
}
export function resolvePhotoUrl(url) {
  const match = /^\/images\/products\/(\d+)-[\w-]+\.svg$/i.exec(String(url || ''));
  return match ? realPhotoForDemo(Number(match[1])) || url : url;
}
function cleanPhoto(url) {
  return typeof url === 'string' && !isPlaceholder(url) && !isDemoIllustration(url) && !/\.svg(?:[?#]|$)/i.test(url);
}
function distinct(urls) {
  return [...new Set(urls.filter(cleanPhoto))];
}
export function mediaForProduct(p) {
  const id = Number(p?.productId ?? p?.id);
  const supplied = distinct([p?.image, p?.mainImageUrl, ...(Array.isArray(p?.images) ? p.images : [])]);
  const expanded = expandedProductFor(p) || EXPANDED_PRODUCTS[repairKey(p)];
  const original = expanded?.photo || realPhotoForDemo(id, p?.name);
  const alternatives = alternativePhotos(p);
  // When the known seed URL is the failed one, try the new source first. Keep any admin-provided URL first.
  const custom = supplied.filter(u => u !== original && !isReferencePhoto(u));
  const candidates = alternatives.length ? supplied.filter(u => u !== original) : supplied;
  const images = distinct([
    ...custom,
    exactLocalPhoto(p),
    ...alternatives,
    ...candidates,
    ...(alternatives.length ? [] : [original])
  ]);
  const main = images[0] || localReference(p);
  return {
    images: images.length ? images.slice(0, 9) : [main],
    main,
    illustrative: isReferencePhoto(main),
    demoOnly: false
  };
}
export function photoCandidates(p, preferred) {
  const media = mediaForProduct(p);
  return distinct([preferred, ...media.images, localReference(p)]);
}
export function photoAttributes(url) {
  return isReferencePhoto(url) ? {
    'data-photo-reference': 'true',
    title: 'Ảnh tham khảo cùng nhóm, có thể khác model'
  } : {
    'data-photo-reference': 'false'
  };
}
export function repairPhotoError(event, p) {
  const el = event.currentTarget;
  const current = el.getAttribute('src');
  const tried = new Set((el.dataset.photoTried || '').split('\n').filter(Boolean));
  tried.add(current);
  el.dataset.photoTried = [...tried].join('\n');
  const candidates = photoCandidates(p);
  const next = candidates.find(url => !tried.has(url));
  if (!next) return;
  el.dataset.photoReference = String(isReferencePhoto(next));
  if (isReferencePhoto(next)) {
    el.title = 'Ảnh tham khảo cùng nhóm, có thể khác model';
    if (!el.alt.includes('ảnh tham khảo')) el.alt += ' – ảnh tham khảo cùng nhóm';
  }
  el.src = next;
}
export function audioForProduct(p) {
  if (p?.audioDemoUrl && !isPlaceholder(p.audioDemoUrl)) return p.audioDemoUrl;
  const expanded = expandedProductFor(p);
  if (expanded?.audio) return expanded.audio;
  const id = Number(p?.productId ?? p?.id);
  const kind = {
    1: 'guitar',
    2: 'guitar',
    3: 'electric',
    4: 'guitar',
    5: 'piano',
    6: 'piano',
    7: 'piano',
    8: 'keyboard',
    9: 'keyboard',
    10: 'drum',
    11: 'drum',
    12: 'violin',
    13: 'violin',
    14: 'ukulele',
    15: 'ukulele',
    16: 'flute',
    17: 'harmonica',
    18: 'tranh',
    19: 'strings',
    20: 'amplifier'
  }[id];
  if (kind) return `/audio/${kind}.wav`;
  const cat = {
    1: 'guitar',
    2: 'piano',
    3: 'keyboard',
    4: 'drum',
    5: 'violin',
    6: 'ukulele',
    7: 'flute',
    8: 'tranh',
    9: 'strings',
    10: 'amplifier'
  }[Number(p?.categoryId)] || 'guitar';
  return `/audio/${cat}.wav`;
}
export const SWATCHES = [
  {
    keys: ['đen', 'black'],
    color: '#19242d'
  },
  {
    keys: ['trắng', 'white'],
    color: '#f6f7f5'
  },
  {
    keys: ['đỏ', 'red'],
    color: '#cf3945'
  },
  {
    keys: ['xanh', 'blue'],
    color: '#2d7baf'
  },
  {
    keys: ['nâu', 'brown'],
    color: '#9b6b40'
  },
  {
    keys: ['gỗ', 'natural', 'vàng'],
    color: '#d9ae72'
  },
  {
    keys: ['bạc', 'silver', 'xám', 'gray', 'grey'],
    color: '#aeb8c2'
  },
  {
    keys: ['hồng', 'pink'],
    color: '#e9a7ba'
  }
];
export function variantColor(v) {
  const label = (v?.color || v?.name || v?.variantName || '').toLowerCase();
  return SWATCHES.find(x => x.keys.some(k => label.includes(k)))?.color || null;
}
