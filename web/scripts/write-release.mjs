// Prepares the Android download for the website from the newest published GitHub Release:
//   - copies the APK and its .sha256 into public/download/ so the site serves them itself
//     (Release assets of a private repository can't be downloaded by visitors), and
//   - writes src/generated/release.json for the Download section.
// Test builds are pre-releases, and /releases/latest skips those, so the list is read instead.
// Usage (CI): GITHUB_TOKEN=... GITHUB_REPOSITORY=owner/repo node scripts/write-release.mjs
import { mkdir, rm, writeFile } from 'node:fs/promises';
import { createHash } from 'node:crypto';
import { fileURLToPath } from 'node:url';

const web = fileURLToPath(new URL('..', import.meta.url));
const jsonOut = `${web}src/generated/release.json`;
const downloadDir = `${web}public/download/`;
const repo = process.env.GITHUB_REPOSITORY ?? 'g4stein/offline-upi-helper';
const token = process.env.GITHUB_TOKEN;
if (!token) throw new Error('GITHUB_TOKEN is required (the repository may be private)');
const headers = {
  Accept: 'application/vnd.github+json',
  Authorization: `Bearer ${token}`,
  'X-GitHub-Api-Version': '2022-11-28',
};

async function get(url, accept) {
  const res = await fetch(url, { headers: accept ? { ...headers, Accept: accept } : headers });
  if (!res.ok) throw new Error(`${url}: HTTP ${res.status}`);
  return res;
}

const releases = await (await get(`https://api.github.com/repos/${repo}/releases?per_page=20`)).json();
const latest = releases.find((r) => !r.draft && r.assets.some((a) => a.name.endsWith('.apk')));
await rm(downloadDir, { recursive: true, force: true });
let data = null;
if (latest) {
  const apk = latest.assets.find((a) => a.name.endsWith('.apk'));
  if (!/^[A-Za-z0-9._-]+\.apk$/.test(apk.name)) throw new Error(`unexpected asset name ${apk.name}`);
  const sumAsset = latest.assets.find((a) => a.name === `${apk.name}.sha256`);
  if (!sumAsset) throw new Error(`${latest.tag_name}: ${apk.name}.sha256 is missing`);
  const sumText = await (await get(sumAsset.url, 'application/octet-stream')).text();
  const sha256 = sumText.trim().split(/\s+/)[0]?.toLowerCase() ?? '';
  if (!/^[0-9a-f]{64}$/.test(sha256)) throw new Error(`${sumAsset.name} does not hold a SHA-256`);

  const bytes = Buffer.from(await (await get(apk.url, 'application/octet-stream')).arrayBuffer());
  const actual = createHash('sha256').update(bytes).digest('hex');
  if (actual !== sha256) throw new Error(`${apk.name}: downloaded SHA-256 ${actual} != published ${sha256}`);
  await mkdir(downloadDir, { recursive: true });
  await writeFile(`${downloadDir}${apk.name}`, bytes);
  await writeFile(`${downloadDir}${apk.name}.sha256`, `${sha256}  ${apk.name}\n`);

  data = {
    tag: latest.tag_name,
    date: latest.published_at.slice(0, 10),
    sizeBytes: bytes.length,
    sha256,
    label: latest.prerelease ? 'Test Build (Debug Signed)' : 'Release',
    assetName: apk.name,
  };
}
await writeFile(jsonOut, `${JSON.stringify(data, null, 2)}\n`);
console.log(data ? `release.json: ${data.tag} (${data.label}), APK copied and checksum verified` : 'release.json: no published Android build yet');
