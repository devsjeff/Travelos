// Runs the Worker on http://localhost:8787 with in-memory D1 and R2. Data is lost when it stops.
// Android emulator reaches it at http://10.0.2.2:8787 (put that in the project's .env as API_BASE_URL).
import { createServer } from 'node:http';
import { readFileSync, existsSync } from 'node:fs';
import worker from '../src/worker.js';
import { d1, r2 } from './shim.mjs';

const env = { DB: d1(), PHOTOS: r2() };
const vars = new URL('../.dev.vars', import.meta.url);
if (existsSync(vars)) {
  for (const line of readFileSync(vars, 'utf8').split(/\r?\n/)) {
    const match = line.match(/^\s*([A-Z_]+)\s*=\s*(.*?)\s*$/);
    if (match && match[2]) env[match[1]] = match[2].replace(/^"|"$/g, '');
  }
}

const port = Number(process.env.PORT || 8787);
createServer(async (req, res) => {
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  const request = new Request(`http://${req.headers.host}${req.url}`, {
    method: req.method,
    headers: req.headers,
    body: ['GET', 'HEAD'].includes(req.method) ? undefined : Buffer.concat(chunks),
  });
  const response = await worker.fetch(request, env);
  res.writeHead(response.status, Object.fromEntries(response.headers));
  res.end(Buffer.from(await response.arrayBuffer()));
  console.log(req.method, req.url, response.status);
}).listen(port, '127.0.0.1', () => console.log(`Travel OS API (local) on http://localhost:${port}`));
