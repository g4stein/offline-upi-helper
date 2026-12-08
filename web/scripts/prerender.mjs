// Renders the page to static HTML so it reads without JavaScript (R3.1).
import { readFile, rm, writeFile } from 'node:fs/promises';
import { fileURLToPath, pathToFileURL } from 'node:url';

const web = fileURLToPath(new URL('..', import.meta.url));
const template = await readFile(`${web}dist/index.html`, 'utf8');
const { render } = await import(pathToFileURL(`${web}dist-ssr/entry-server.js`).href);
if (!template.includes('<!--app-->')) throw new Error('index.html is missing the <!--app--> marker');
await writeFile(`${web}dist/index.html`, template.replace('<!--app-->', render()));
await rm(`${web}dist-ssr`, { recursive: true, force: true });
console.log('Pre-rendered dist/index.html');
