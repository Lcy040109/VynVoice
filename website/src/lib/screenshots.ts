import fs from 'node:fs';
import path from 'node:path';

export interface ScreenshotItem {
  filename: string;
  src: string;
  label: string;
}

const IMAGE_EXTS = new Set(['.png', '.jpg', '.jpeg', '.webp']);

export function getRealScreenshots(baseUrl: string): ScreenshotItem[] {
  const dir = path.resolve(process.cwd(), 'public/screenshots');
  if (!fs.existsSync(dir)) return [];

  const normalizedBase = baseUrl.endsWith('/') ? baseUrl : `${baseUrl}/`;
  const files = fs
    .readdirSync(dir)
    .filter((f) => IMAGE_EXTS.has(path.extname(f).toLowerCase()))
    .sort((a, b) => a.localeCompare(b));

  return files.map((filename) => {
    const stem = path.basename(filename, path.extname(filename));
    const label = stem.replace(/^\d+[-_]?/, '').replace(/[-_]+/g, ' ').trim() || filename;
    return {
      filename,
      src: `${normalizedBase}screenshots/${encodeURIComponent(filename)}`,
      label,
    };
  });
}
