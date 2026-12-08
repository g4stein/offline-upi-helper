// Fails the build if assets escape the base path, the page loads anything from another origin,
// a third-party brand name slips into user-facing text, or JavaScript exceeds the size budget.
import { readdir, readFile } from 'node:fs/promises';
import { gzipSync } from 'node:zlib';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const dist = fileURLToPath(new URL('../dist/', import.meta.url));
const base = process.env.VITE_BASE ? `/${process.env.VITE_BASE.replace(/^\/+|\/+$/g, '')}/` : '/';
// Only the source-code link may point elsewhere, and only when VITE_SOURCE_URL is set.
const allowedLink = /^https:\/\/github\.com\/g4stein\/offline-upi-helper\/?$/;
// Keep in step with requirement R1: no third-party company, product or app names.
const brands = /\b(google|gpay|phonepe|paytm|bhim|npci|whatsapp|instagram|chrome|safari|apple|iphone|ios|amazon|cred|mobikwik|airtel|jio|bsnl)\b/i;
const JS_BUDGET = 60 * 1024;

async function files(dir) {
  const out = [];
  for (const entry of await readdir(dir, { withFileTypes: true })) {
    const path = join(dir, entry.name);
    out.push(...(entry.isDirectory() ? await files(path) : [path]));
  }
  return out;
}

const errors = [];
let jsGzip = 0;
for (const path of await files(dist)) {
  const name = path.slice(dist.length);
  if (name.startsWith('download/')) continue; // the APK and its checksum
  if (/\.(js|css|html)$/.test(name)) {
    const raw = await readFile(path, 'utf8');
    // License banners in comments are not requests.
    const text = name.endsWith('.html') ? raw : raw.replace(/\/\*[\s\S]*?\*\//g, '');
    if (name.endsWith('.js')) jsGzip += gzipSync(raw).length;
    for (const [, url] of text.matchAll(/(?:src|href)=["']([^"']+)["']|url\(["']?([^"')]+)/g)) {
      if (url?.startsWith('/') && !url.startsWith('//') && !url.startsWith(base)) errors.push(`${name}: ${url} is outside base ${base}`);
    }
    for (const [url] of text.matchAll(/https?:\/\/[^\s"'`)<>]+/g)) {
      const harmless = url.startsWith('http://www.w3.org/') || allowedLink.test(url) || url.startsWith('https://react.dev/');
      if (!harmless) errors.push(`${name}: external URL ${url}`);
    }
    if (name.endsWith('.html')) {
      const visible = text.replace(/<script[\s\S]*?<\/script>/g, '').replace(/<[^>]+>/g, ' ');
      const hit = visible.match(brands);
      if (hit) errors.push(`${name}: user-facing text names a third-party brand: "${hit[0]}"`);
    }
  }
}
if (jsGzip > JS_BUDGET) errors.push(`JavaScript is ${(jsGzip / 1024).toFixed(1)} KB gzip, budget ${JS_BUDGET / 1024} KB`);
for (const e of errors) console.error(`dist check: ${e}`);
if (!errors.length) console.log(`dist check passed (base ${base}, JS ${(jsGzip / 1024).toFixed(1)} KB gzip)`);
process.exit(errors.length ? 1 : 0);
