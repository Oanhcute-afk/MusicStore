// Optional: run from frontend using Node 18+ (recommended Node 20+).
// Only download photos from sources already specified in the patch; no DB edits.
import fs from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const source = await fs.readFile(path.join(root, 'src/photoRepair.js'), 'utf8');
const match = source.match(/export const REPAIR_PHOTOS = (\{[\s\S]*?\});/);
if (!match) throw Error('Không tìm thấy danh sách URL');
const urls = JSON.parse(match[1]);
const target = path.join(root, 'public/images/photo-repair/exact');
await fs.mkdir(target, {
  recursive: true
});
const map = {};
function ext(b) {
  if (b[0] === 255 && b[1] === 216 && b[2] === 255) return 'jpg';
  if (b.subarray(0, 8).equals(Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]))) return 'png';
  if (b.toString('ascii', 0, 4) === 'RIFF' && b.toString('ascii', 8, 12) === 'WEBP') return 'webp';
  return null;
}
for (const [key, links] of Object.entries(urls)) {
  for (const e of ['jpg', 'png', 'webp']) {
    try {
      const b = await fs.readFile(path.join(target, `${key}.${e}`));
      if (ext(b) === e && b.length > 1000) {
        map[key] = `/images/photo-repair/exact/${key}.${e}`;
        break;
      }
    } catch { }
  }
  if (map[key]) {
    console.log('CÓ SẴN', key);
    continue;
  }
  for (const url of links) {
    try {
      const r = await fetch(url, {
        signal: AbortSignal.timeout(12000),
        headers: {
          'User-Agent': 'Mozilla/5.0',
          'Accept': 'image/avif,image/webp,image/png,image/jpeg,image/*;q=0.9'
        }
      });
      if (!r.ok) throw Error('HTTP ' + r.status);
      const b = Buffer.from(await r.arrayBuffer());
      const e = ext(b);
      if (!e || b.length < 1000 || b.length > 20 * 1024 * 1024) throw Error('Không phải ảnh hợp lệ hoặc quá lớn');
      await fs.writeFile(path.join(target, `${key}.${e}`), b);
      map[key] = `/images/photo-repair/exact/${key}.${e}`;
      console.log('OK', key);
      break;
    } catch (e) {
      console.log('Bỏ qua nguồn:', key, e.message);
    }
  }
  if (!map[key]) console.log('DỰ PHÒNG:', key);
}
await fs.writeFile(path.join(root, 'src/localExactPhotos.js'), '// Generated from verified image signatures.\nexport const LOCAL_EXACT_PHOTOS = ' + JSON.stringify(map, null, 2) + ';\n');
console.log(`Đã lưu ${Object.keys(map).length}/${Object.keys(urls).length} ảnh đúng model. Các ảnh còn lại dùng nguồn dự phòng.`);
