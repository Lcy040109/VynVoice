import fs from 'node:fs';
import path from 'node:path';

export interface ReleaseAsset {
  name: string;
  size: number;
  downloadUrl: string;
}

export interface ReleaseInfo {
  tagName: string;
  version: string;
  title: string;
  publishedAt: string;
  htmlUrl: string;
  body: string;
  apkAsset: ReleaseAsset | null;
  sha256Asset: ReleaseAsset | null;
  prerelease: boolean;
}

export const GITHUB_OWNER = 'Lcy040109';
export const GITHUB_REPO = 'VynVoice';
export const GITHUB_REPO_URL = `https://github.com/${GITHUB_OWNER}/${GITHUB_REPO}`;
export const GITHUB_ISSUES_URL = `${GITHUB_REPO_URL}/issues`;
export const GITHUB_RELEASES_URL = `${GITHUB_REPO_URL}/releases`;
export const GITHUB_API_RELEASES = `https://api.github.com/repos/${GITHUB_OWNER}/${GITHUB_REPO}/releases?per_page=30`;

export function formatBytes(bytes: number): string {
  if (!bytes || bytes <= 0) return '—';
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function formatDate(iso: string, locale: 'zh-CN' | 'zh-TW' | 'en' = 'zh-CN'): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso.slice(0, 10);
  try {
    return new Intl.DateTimeFormat(locale, {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
    }).format(d);
  } catch {
    return iso.slice(0, 10);
  }
}

export function extractReleaseBullets(body: string): string[] {
  if (!body) return [];
  const clean = body.split(/^---$/m)[0] ?? body;
  const lines = clean.replace(/\r\n/g, '\n').split('\n');
  const bullets: string[] = [];
  for (const raw of lines) {
    const line = raw.trim();
    if (!line || line.startsWith('#') || line.startsWith('>')) continue;
    if (line.startsWith('- ') || line.startsWith('* ')) {
      bullets.push(line.slice(2).replace(/\*\*/g, '').trim());
    }
  }
  return bullets;
}

function loadFallbackRelease(): ReleaseInfo {
  let version = '2.0.0';
  let syncedAt = '2026-12-25T16:22:23Z';
  try {
    const syncPath = path.resolve(process.cwd(), '../branding/sync-state.json');
    if (fs.existsSync(syncPath)) {
      const data = JSON.parse(fs.readFileSync(syncPath, 'utf8'));
      if (data.version_name) version = String(data.version_name);
      if (data.synced_at) syncedAt = String(data.synced_at);
    }
  } catch {
    // ignore fallback read errors
  }
  const tagName = `v${version}`;
  return {
    tagName,
    version,
    title: `VynVoice（灵语） ${tagName}`,
    publishedAt: syncedAt,
    htmlUrl: `${GITHUB_RELEASES_URL}/tag/${tagName}`,
    body: '',
    apkAsset: {
      name: `VynVoice-${version}.apk`,
      size: 465963,
      downloadUrl: `${GITHUB_RELEASES_URL}/download/${tagName}/VynVoice-${version}.apk`,
    },
    sha256Asset: {
      name: `VynVoice-${version}.apk.sha256`,
      size: 85,
      downloadUrl: `${GITHUB_RELEASES_URL}/download/${tagName}/VynVoice-${version}.apk.sha256`,
    },
    prerelease: false,
  };
}

let cachedReleases: ReleaseInfo[] | null = null;

export async function getReleases(): Promise<ReleaseInfo[]> {
  if (cachedReleases) return cachedReleases;

  const headers: Record<string, string> = {
    Accept: 'application/vnd.github+json',
    'User-Agent': 'VynVoice-Website-Builder',
  };
  const token = process.env.GITHUB_TOKEN || process.env.GH_TOKEN;
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  try {
    const resp = await fetch(GITHUB_API_RELEASES, { headers });
    if (resp.ok) {
      const items = (await resp.json()) as Array<Record<string, any>>;
      const mapped: ReleaseInfo[] = items
        .filter((r) => !r.draft)
        .map((r) => {
          const tagName = String(r.tag_name || '');
          const version = tagName.replace(/^v/i, '');
          const assets = Array.isArray(r.assets) ? r.assets : [];
          const apk = assets.find((a) => String(a.name || '').toLowerCase().endsWith('.apk'));
          const sha = assets.find((a) => String(a.name || '').toLowerCase().endsWith('.sha256'));
          return {
            tagName,
            version,
            title: String(r.name || `VynVoice ${tagName}`),
            publishedAt: String(r.published_at || r.created_at || ''),
            htmlUrl: String(r.html_url || `${GITHUB_RELEASES_URL}/tag/${tagName}`),
            body: String(r.body || ''),
            apkAsset: apk
              ? {
                  name: String(apk.name),
                  size: Number(apk.size || 0),
                  downloadUrl: String(apk.browser_download_url || ''),
                }
              : null,
            sha256Asset: sha
              ? {
                  name: String(sha.name),
                  size: Number(sha.size || 0),
                  downloadUrl: String(sha.browser_download_url || ''),
                }
              : null,
            prerelease: Boolean(r.prerelease),
          };
        });

      if (mapped.length > 0) {
        cachedReleases = mapped;
        return mapped;
      }
    }
  } catch {
    // fallback to local sync-state.json when offline
  }

  cachedReleases = [loadFallbackRelease()];
  return cachedReleases;
}

export async function getLatestRelease(): Promise<ReleaseInfo> {
  const all = await getReleases();
  return all.find((r) => !r.prerelease) || all[0];
}
