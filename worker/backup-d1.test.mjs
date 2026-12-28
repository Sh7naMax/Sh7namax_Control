import test from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { existsSync, mkdtempSync, readFileSync, rmSync, statSync } from 'node:fs';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { remoteDatabaseId } from './backup-d1.mjs';

const require = createRequire(import.meta.url);
const root = fileURLToPath(new URL('../', import.meta.url));
const wranglerPackage = require.resolve('wrangler/package.json');
const wrangler = path.join(path.dirname(wranglerPackage), 'bin', 'wrangler.js');
const script = fileURLToPath(new URL('./backup-d1.mjs', import.meta.url));
const config = fileURLToPath(new URL('./wrangler.toml', import.meta.url));
const schema = fileURLToPath(new URL('./schema.sql', import.meta.url));
const env = { ...process.env, CI: 'true', WRANGLER_SEND_METRICS: 'false', NODE_NO_WARNINGS: '1' };

function run(args, command = script) {
  const result = spawnSync(process.execPath, [command, ...args], { cwd: root, env, encoding: 'utf8', timeout: 90000 });
  if (result.error) throw result.error;
  return result;
}
function success(result) { assert.equal(result.status, 0, result.stderr || result.stdout); }
function fixture() {
  const directory = mkdtempSync(path.join(tmpdir(), 'nabda-backup-test-'));
  const state = path.join(directory, 'source');
  const sql = "INSERT INTO users (id,email,name,email_verified) VALUES ('fixture-user','fixture@example.test','Fixture',1); INSERT INTO audit_log (id,actor,action,entity_type,entity_id,details) VALUES ('fixture-audit','fixture','fixture.only','test','fixture-user','{}');";
  success(run(['d1', 'execute', 'DB', '--local', '--persist-to', state, '--config', config, '--file', schema, '--yes', '--json'], wrangler));
  success(run(['d1', 'execute', 'DB', '--local', '--persist-to', state, '--config', config, '--command', sql, '--yes', '--json'], wrangler));
  return { directory, state };
}

function argumentsFor(state, output, restore) { return ['--source', 'local', '--local-state', state, '--output', output, '--restore-state', restore]; }

test('remote preflight rejects a placeholder or malformed ID without any network call', () => {
  assert.throws(() => remoteDatabaseId({ id: '00000000-0000-0000-0000-000000000000' }), /تجريبي/);
  assert.throws(() => remoteDatabaseId({ id: 'invalid' }), /غير صالح/);
  assert.equal(remoteDatabaseId({ id: '12345678-1234-4234-8234-123456789abc' }), '12345678-1234-4234-8234-123456789abc');
});

test('local D1 backup restores independently and preserves schema, rows and private file modes', () => {
  const { directory, state } = fixture();
  try {
    const output = path.join(directory, 'backup.sql'), restore = path.join(directory, 'restore');
    const result = run(argumentsFor(state, output, restore)); success(result);
    const summary = JSON.parse(result.stdout), manifest = JSON.parse(readFileSync(`${output}.json`, 'utf8'));
    assert.equal(summary.source, 'local'); assert.equal(summary.restore_verified, true); assert.equal(summary.production_modified, false);
    assert.equal(manifest.tables.users.count, 1); assert.equal(manifest.tables.audit_log.count, 1); assert.equal(manifest.tables.wallets.count, 5); assert.equal(manifest.tables.gateways.count, 2);
    assert.equal(manifest.integrity, 'ok'); assert.equal(manifest.foreign_key_check, 'ok'); assert.equal(manifest.migration_permission, false);
    assert.equal(statSync(output).mode & 0o777, 0o600); assert.equal(statSync(`${output}.json`).mode & 0o777, 0o600);
    assert.match(readFileSync(output, 'utf8'), /fixture@example\.test/); assert.doesNotMatch(readFileSync(`${output}.json`, 'utf8'), /fixture@example\.test/);
    assert.equal(existsSync(path.join(restore, 'v3', 'd1')), true);
  } finally { rmSync(directory, { recursive: true, force: true }); }
});

test('backup rejects an overlapping restore and refuses to overwrite an existing backup', () => {
  const { directory, state } = fixture();
  try {
    const overlap = run(argumentsFor(state, path.join(directory, 'overlap.sql'), path.join(state, 'restore')));
    assert.notEqual(overlap.status, 0); assert.match(overlap.stderr, /منفصل/); assert.equal(existsSync(path.join(directory, 'overlap.sql')), false);
    const missing = run(argumentsFor(path.join(directory, 'missing-state'), path.join(directory, 'missing.sql'), path.join(directory, 'missing-restore')));
    assert.notEqual(missing.status, 0); assert.match(missing.stderr, /لم أجد قاعدة الربط/); assert.equal(existsSync(path.join(directory, 'missing.sql')), false);
    const output = path.join(directory, 'backup.sql'), first = run(argumentsFor(state, output, path.join(directory, 'restore'))); success(first);
    const again = run(argumentsFor(state, output, path.join(directory, 'restore-2'))); assert.notEqual(again.status, 0); assert.match(again.stderr, /موجود مسبقًا/); assert.equal(existsSync(path.join(directory, 'restore-2')), false);
  } finally { rmSync(directory, { recursive: true, force: true }); }
});
