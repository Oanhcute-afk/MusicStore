import { LOCAL_EXACT_PHOTOS } from './localExactPhotos';
// Photo repair: original/administrator photos, alternate source, then bundled real reference photo.
// Bundled photos are extracted from user-provided screenshots/video; they are not generated illustrations.
export const PHOTO_ROOT = '/images/photo-repair/';
export const LOCAL_PHOTO = kind => `${PHOTO_ROOT}${kind}.webp`;
export const REPAIR_PHOTOS = {
  "trong-pearl-export-exx": [
    "https://borsarionline.b-cdn.net/media/catalog/product/cache/1/image/650x/040ec09b1e35df139433887a97daa66f/p/e/pearl-exx725cbk-1.jpg",
    "https://images.ludimusic.com/Imagens/Catalogo/Produtos/237952/48e3843e-7889-4b3f-bb56-c3478f44d70c_922.jpg"
  ],
  "piano-yamaha-gb1k": ["https://ca.yamaha.com/en/files/gp_product_gb1_tcm140-1630200.jpg"],
  "piano-nux-npk10": ["https://lifemusique.com/store/public/uploads/1339539338NPK-10.jpg"],
  "guitar-taylor-214ce": [
    "https://www.do-re.com.tr/taylor-214ce-grand-auditorium-ceviz-ladin-elektro-akustik-gitar-natural-e1ab27ed6ca16543f9cf59fdccf99174-dd9dbc9e7314faee727e2ab5f0c74bc7-max-pp.jpg",
    "https://roundhillmusicco.com/cdn/shop/files/RHG144_Taylor_1-Front_Black_3172.png?v=1756490121"
  ],
  "guitar-lava-me3": ["https://rguitars.co.uk/cdn/shop/files/lava-me3-36-with-space-bag-space-grey-854165.jpg?v=1760406675"],
  "audio-akai-mpkmini-mk3": ["https://static.bax-shop.es/image/product/678738/2338861/233dfc22/1596716311MPKminiMKIII_black_1.jpg?key=og"],
  "dan-tranh-17-day": ["https://jp.larkinthemorning.com/cdn/shop/products/STR236_1_c3cc6188-7d26-4e26-9d8e-05cd3549de1f.jpg?v=1776095349"],
  "amp-yamaha-thr10ii": ["https://www.chicagomusicexchange.com/cdn/shop/files/yamaha-amps-modeling-amps-yamaha-thr10ii-guitar-amplifier-thr10ii-u5-30558816895111_grande.jpg?v=1691442475"],
  "audio-boss-katana50gen3": ["https://www.chamberlainmusic.com/cdn/shop/files/ktn5-_1.jpg?v=1716453812"],
  "audio-audio-technica-athm50x": ["https://www.pbtech.co.nz/imgprod/H/S/HSTATC26376.jpg?h=1240983471"]
};
const normal = s => String(s || '').toLowerCase().normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd');
export function repairKey(p) {
  const n = normal(p?.name || p?.productName),
    s = p?.slug;
  if (s && REPAIR_PHOTOS[s]) return s;
  if (/pearl export/.test(n)) return 'trong-pearl-export-exx';
  if (/gb1k/.test(n)) return 'piano-yamaha-gb1k';
  if (/npk[- ]?10/.test(n)) return 'piano-nux-npk10';
  if (/214ce/.test(n)) return 'guitar-taylor-214ce';
  if (/lava me ?3/.test(n)) return 'guitar-lava-me3';
  if (/mpk mini/.test(n)) return 'audio-akai-mpkmini-mk3';
  if (/dan tranh/.test(n) || Number(p?.id) === 18 && !n) return 'dan-tranh-17-day';
  if (/thr10ii/.test(n) || Number(p?.id) === 20 && !n) return 'amp-yamaha-thr10ii';
  if (/katana.*50/.test(n)) return 'audio-boss-katana50gen3';
  if (/ath-m50x/.test(n)) return 'audio-audio-technica-athm50x';
  return null;
}
// The filename represents the instrument family, not a promise of exact model.
export function photoKind(p) {
  const n = normal(p?.name || p?.productName),
    c = Number(p?.categoryId),
    id = Number(p?.id ?? p?.productId);
  if (/grand piano|piano co|upright/.test(n)) return 'upright';
  if (/ydp|arius/.test(n)) return 'digital-console';
  if (/piano/.test(n)) return 'digital';
  if (/ampli|amplifier/.test(n)) return /acoustic|thr/.test(n) ? 'acamp' : 'amp';
  if (/tai nghe|headphone|kiem am|studio monitor/.test(n)) return 'monitor';
  if (/microphone|micro\b/.test(n)) return 'microphone';
  if (/audio interface|scarlett/.test(n)) return 'interface';
  if (/mixer/.test(n)) return 'mixer';
  if (/midi controller/.test(n)) return 'keyboard';
  if (/day guitar|phu kien/.test(n)) return 'strings';
  if (/guitar/.test(n)) return /bass/.test(n) ? 'bass' : /classic/.test(n) ? 'classic' : /dien|electric/.test(n) ? 'electric' : 'acoustic';
  if (/cajon/.test(n)) return 'cajon';
  if (/snare/.test(n)) return 'snare';
  if (/spd-sx|pad roland/.test(n)) return 'drum-pad';
  if (/trong co|bo trong|roadshow|imperialstar|export/.test(n)) return 'drum-acoustic';
  if (/trong|drum/.test(n)) return 'drum-electric';
  if (/ukulele/.test(n)) return 'ukulele';
  if (/cello/.test(n)) return 'cello';
  if (/violin dien|electric violin/.test(n)) return 'electric-violin';
  if (/violin/.test(n)) return 'violin';
  if (/saxophone/.test(n)) return 'sax';
  if (/trumpet/.test(n)) return 'trumpet';
  if (/trombone|sao|flute|recorder/.test(n)) return 'trombone';
  if (/harmonica/.test(n)) return 'harmonica';
  if (/keyboard|organ|synthesizer/.test(n)) return 'keyboard';
  if (/day guitar|phu kien/.test(n)) return 'strings';
  if (/dan tranh/.test(n)) return 'acoustic';
  const seed = {
    1: 'acoustic',
    2: 'acoustic',
    3: 'electric',
    4: 'classic',
    5: 'digital',
    6: 'digital',
    7: 'digital',
    8: 'keyboard',
    9: 'keyboard',
    10: 'drum-electric',
    11: 'drum-acoustic',
    12: 'violin',
    13: 'violin',
    14: 'ukulele',
    15: 'ukulele',
    16: 'trombone',
    17: 'harmonica',
    18: 'acoustic',
    19: 'strings',
    20: 'acamp'
  };
  return {
    1: 'acoustic',
    2: 'digital',
    3: 'keyboard',
    4: 'drum-electric',
    5: 'violin',
    6: 'ukulele',
    7: 'sax',
    8: 'acoustic',
    9: 'strings',
    10: 'monitor'
  }[c] || seed[id] || 'acoustic';
}
export function localReference(p) {
  return LOCAL_PHOTO(photoKind(p));
}
export function isReferencePhoto(url) {
  return String(url || '').startsWith(PHOTO_ROOT) && !String(url).startsWith(PHOTO_ROOT + 'exact/');
}
export function alternativePhotos(p) {
  const key = repairKey(p);
  return key ? REPAIR_PHOTOS[key] || [] : [];
}
export function exactLocalPhoto(p) {
  return LOCAL_EXACT_PHOTOS[repairKey(p)] || null;
}
