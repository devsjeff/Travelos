// Local stand-ins for Cloudflare D1 and R2 so the Worker can be tested with plain Node (no installs, no account).
import { DatabaseSync } from 'node:sqlite';
import { readFileSync } from 'node:fs';

export function d1(file = ':memory:') {
  const db = new DatabaseSync(file);
  db.exec(readFileSync(new URL('../schema.sql', import.meta.url), 'utf8'));
  const statement = (sql, args = []) => ({
    bind: (...next) => statement(sql, next),
    first: async () => db.prepare(sql).get(...args) ?? null,
    all: async () => ({ results: db.prepare(sql).all(...args) }),
    run: async () => ({ meta: { changes: Number(db.prepare(sql).run(...args).changes) } }),
  });
  return { prepare: (sql) => statement(sql) };
}

export function r2() {
  const objects = new Map();
  return {
    put: async (key, value, options) => { objects.set(key, { body: Buffer.from(value), httpMetadata: options?.httpMetadata }); },
    get: async (key) => objects.get(key) ?? null,
    delete: async (key) => { objects.delete(key); },
  };
}
