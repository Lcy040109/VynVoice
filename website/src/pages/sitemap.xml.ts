import type { APIRoute } from 'astro';

const ROUTES = [
  '',
  'downloads/',
  'docs/',
  'about/',
  'zh-tw/',
  'zh-tw/downloads/',
  'zh-tw/docs/',
  'zh-tw/about/',
  'en/',
  'en/downloads/',
  'en/docs/',
  'en/about/',
];

export const GET: APIRoute = ({ site }) => {
  const origin = (site?.toString() || 'https://lcy040109.github.io').replace(/\/+$/, '');
  const base = (import.meta.env.BASE_URL || '/VynVoice').replace(/\/+$/, '');
  const lastmod = new Date().toISOString().slice(0, 10);

  const urls = ROUTES.map((route) => {
    const loc = `${origin}${base}/${route}`;
    const priority = route === '' || route === 'zh-tw/' || route === 'en/' ? '1.0' : '0.8';
    return `  <url>\n    <loc>${loc}</loc>\n    <lastmod>${lastmod}</lastmod>\n    <priority>${priority}</priority>\n  </url>`;
  }).join('\n');

  const xml = `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls}\n</urlset>\n`;

  return new Response(xml, {
    headers: {
      'Content-Type': 'application/xml; charset=utf-8',
    },
  });
};
