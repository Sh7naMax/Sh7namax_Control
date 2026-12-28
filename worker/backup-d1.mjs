import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { constants, chmodSync, copyFileSync, existsSync, lstatSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, realpathSync, rmSync, symlinkSync, statSync, writeFileSync } from 'node:fs';
import { createHash, createHmac } from 'node:crypto';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { fileURLToPath } from 'node:url';

const require = createRequire(import.meta.url);
const wranglerPackage = require.resolve('wrangler/package.json');
const wranglerExecutable = path.join(path.dirname(wranglerPackage), 'bin', 'wrangler.js');
const configPath = fileURLToPath(new URL('./wrangler.toml', import.meta.url));
const repoPath = path.resolve(path.dirname(configPath), '..');
const requiredTables = ['audit_log', 'catalog_items', 'catalog_packages', 'deposits', 'orders', 'settings', 'users', 'wallets'];
const zeroUuid = '00000000-0000-0000-0000-000000000000';
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const quote = (value) => `"${value.replaceAll('"', '""')}"`;
const sha = (value) => createHash('sha256').update(value).digest('hex');
const within = (parent, child) => { const relative = path.relative(parent, child); return relative === '' || (relative !== '..' && !relative.startsWith(`..${path.sep}`) && !path.isAbsolute(relative)); };

function entry(value) { try { return lstatSync(value); } catch (error) { if (error.code === 'ENOENT') return null; throw error; } }

function canonical(value) {
  const absolute = path.resolve(value);
  let current = absolute, suffix = [];
  while (!entry(current)) { suffix.unshift(path.basename(current)); current = path.dirname(current); }
  return path.join(realpathSync(current), ...suffix);
}

function configDatabase(text = readFileSync(configPath, 'utf8')) {
  const blocks = text.split(/^\s*\[\[d1_databases\]\]\s*$/m).slice(1);
  for (const block of blocks) {
    const body = block.split(/^\s*\[/m)[0];
    const value = (key) => body.match(new RegExp(`^\\s*${key}\\s*=\\s*["']([^"']+)["']`, 'm'))?.[1];
    if (value('binding') === 'DB') return { name: value('database_name'), id: value('database_id'), preview: value('preview_database_id') };
  }
  throw new Error('ربط D1 باسم DB غير موجود في worker/wrangler.toml.');
}

export function remoteDatabaseId(config) {
  if (!config?.id || !uuid.test(config.id) || config.id === zeroUuid) throw new Error('معرّف D1 في worker/wrangler.toml ما زال تجريبيًا أو غير صالح. ثبّت معرّف قاعدة الهدف الفعلي قبل النسخ البعيد.');
  return config.id;
}

function args(argv) {
  const options = {};
  for (let i = 0; i < argv.length; i++) {
    const key = argv[i];
    if (key === '--help') return { help: true };
    if (!['--source', '--local-state', '--output', '--restore-state'].includes(key)) throw new Error(`خيار غير معروف: ${key}`);
    if (!argv[i + 1] || argv[i + 1].startsWith('--')) throw new Error(`قيمة مفقودة للخيار ${key}.`);
    if (Object.hasOwn(options, key)) throw new Error(`الخيار مكرر: ${key}.`);
    options[key] = argv[++i];
  }
  if (!['local', 'remote'].includes(options['--source'])) throw new Error('حدد --source local أو --source remote.');
  if (!options['--output']) throw new Error('حدد --output بمسار ملف SQL خارج المستودع.');
  if (options['--source'] === 'local' && !options['--local-state']) throw new Error('حدد --local-state لمسار حالة D1 المحلية المصدر.');
  if (options['--source'] === 'remote' && options['--local-state']) throw new Error('--local-state مخصص للمصدر المحلي فقط.');
  return options;
}

function assertEmptyTarget(target) {
  const info = entry(target);
  if (info && (info.isSymbolicLink() || !info.isDirectory() || readdirSync(target).length)) throw new Error('مسار الاستعادة يجب أن يكون جديدًا أو مجلدًا فارغًا؛ لن أكتب فوق بيانات موجودة.');
}

function preflight(options) {
  const output = canonical(options['--output']);
  const restore = canonical(options['--restore-state'] || `${options['--output']}.restore-state`);
  const source = options['--local-state'] ? canonical(options['--local-state']) : null;
  if (path.extname(output) !== '.sql') throw new Error('اسم النسخة يجب أن ينتهي بـ .sql.');
  if (within(repoPath, output) || within(repoPath, restore)) throw new Error('النسخة ومسار الاستعادة يجب أن يكونا خارج المستودع؛ لا تُرفع بيانات D1 إلى Git.');
  if (source && (within(source, restore) || within(restore, source))) throw new Error('مسار الاستعادة يجب أن يكون منفصلًا عن المصدر المحلي.');
  if (within(restore, output) || within(output, restore)) throw new Error('ملف النسخة ومسار الاستعادة يجب أن يكونا منفصلين.');
  if (existsSync(output) || existsSync(`${output}.json`)) throw new Error('ملف النسخة أو تقريرها موجود مسبقًا؛ اختر اسمًا جديدًا.');
  assertEmptyTarget(restore);
  return { output, restore, source };
}

function localDatabase(state, databaseId) {
  const base = path.join(state, 'v3', 'd1');
  const namespace = 'miniflare-D1DatabaseObject';
  const key = createHash('sha256').update(namespace).digest();
  const name = createHmac('sha256', key).update(databaseId).digest().subarray(0, 16);
  const id = Buffer.concat([name, createHmac('sha256', key).update(name).digest().subarray(0, 16)]).toString('hex');
  const modern = path.join(base, namespace, `${id}.sqlite`), legacy = path.join(base, databaseId, 'db.sqlite');
  if (existsSync(modern) && statSync(modern).isFile()) return modern;
  if (existsSync(legacy) && statSync(legacy).isFile()) return legacy;
  throw new Error('لم أجد قاعدة الربط DB في حالة D1 المحلية؛ تحقق من المسار ومعرّف الربط قبل النسخ.');
}

function wrangler(args) {
  const result = spawnSync(process.execPath, [wranglerExecutable, ...args], { cwd: repoPath, encoding: 'utf8', maxBuffer: 16 * 1024 * 1024, timeout: 900000, env: { ...process.env, CI: 'true', WRANGLER_SEND_METRICS: 'false' } });
  if (result.error) throw new Error(`تعذّر تشغيل Wrangler: ${result.error.message}`);
  if (result.status !== 0) {
    const message = `${result.stderr || ''}\n${result.stdout || ''}`.replace(/https?:\/\/[^\s]+/g, '[URL redacted]').replace(/\u001b\[[0-9;]*m/g, '').trim();
    throw new Error(`فشل Wrangler (${result.status ?? 'unknown'}): ${message || 'بدون تفاصيل'}`);
  }
  return result.stdout;
}

function exportLocal(state, temporarySql) {
  const scratch = mkdtempSync(path.join(tmpdir(), 'sh7namax-d1-config-'));
  try {
    const config = path.join(scratch, 'wrangler.toml');
    copyFileSync(configPath, config);
    mkdirSync(path.join(scratch, '.wrangler'));
    symlinkSync(state, path.join(scratch, '.wrangler', 'state'), 'dir');
    wrangler(['d1', 'export', 'DB', '--local', '--config', config, '--output', temporarySql]);
  } finally { rmSync(scratch, { recursive: true, force: true }); }
}

function hashRows(statement) {
  const hash = createHash('sha256'); let count = 0;
  for (const row of statement.iterate()) { hash.update(JSON.stringify(Object.values(row))); hash.update('\n'); count++; }
  return { count, sha256: hash.digest('hex') };
}

export function snapshot(db) {
  const integrity = db.prepare('PRAGMA integrity_check').all().map((row) => row.integrity_check);
  if (integrity.length !== 1 || integrity[0] !== 'ok') throw new Error('فشل integrity_check في قاعدة البيانات.');
  if (db.prepare('PRAGMA foreign_key_check').get()) throw new Error('فشل foreign_key_check؛ توجد علاقات غير صالحة.');
  const objects = db.prepare("SELECT type,name,tbl_name,sql FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' AND name NOT LIKE '_cf_%' AND type IN ('table','index','trigger','view') ORDER BY type,name").all();
  const names = objects.filter((object) => object.type === 'table').map((object) => object.name);
  for (const name of requiredTables) if (!names.includes(name)) throw new Error(`النسخة لا تحتوي جدول ${name}؛ تحقق من قاعدة الهدف.`);
  const tables = {};
  for (const name of names) {
    const columns = db.prepare(`PRAGMA table_xinfo(${quote(name)})`).all().filter((column) => column.hidden !== 1).map((column) => column.name);
    if (!columns.length) throw new Error(`لا يمكن التحقق من أعمدة الجدول ${name}.`);
    const select = columns.map((column, index) => `quote(${quote(column)}) AS ${quote(`c${index}`)}`).join(',');
    const order = columns.map((_, index) => index + 1).join(',');
    tables[name] = hashRows(db.prepare(`SELECT ${select} FROM ${quote(name)} ORDER BY ${order}`));
  }
  const sequence = db.prepare("SELECT name FROM sqlite_master WHERE name = 'sqlite_sequence'").get();
  if (sequence) tables.sqlite_sequence = hashRows(db.prepare('SELECT quote(name),quote(seq) FROM sqlite_sequence ORDER BY 1,2'));
  return { integrity: 'ok', foreign_key_check: 'ok', schema_sha256: sha(JSON.stringify(objects)), tables };
}

function snapshotFile(file) {
  const db = new DatabaseSync(file, { readOnly: true });
  try { return snapshot(db); } finally { db.close(); }
}

function snapshotSql(sql) {
  const db = new DatabaseSync(':memory:');
  try { db.exec('PRAGMA foreign_keys=OFF;'); db.exec(sql); db.exec('PRAGMA foreign_keys=ON;'); return snapshot(db); } finally { db.close(); }
}

function compare(expected, actual, label) {
  assert.deepEqual(actual, expected, `${label}: اختلاف في مخطط قاعدة البيانات أو عدد الصفوف أو بصمتها.`);
}

function publish(source, output) { copyFileSync(source, output, constants.COPYFILE_EXCL); chmodSync(output, 0o600); }

async function main() {
  const options = args(process.argv.slice(2));
  if (options.help) { console.log('Usage: node worker/backup-d1.mjs --source local --local-state /absolute/source --output /absolute/backup.sql [--restore-state /absolute/empty-target]\n       node worker/backup-d1.mjs --source remote --output /absolute/backup.sql [--restore-state /absolute/empty-target]'); return; }
  const config = configDatabase();
  if (options['--source'] === 'remote') remoteDatabaseId(config);
  const localId = config.preview || config.id;
  if (!localId) throw new Error('معرّف الربط المحلي DB غير موجود.');
  const paths = preflight(options);
  if (paths.source) snapshotFile(localDatabase(paths.source, localId));
  mkdirSync(path.dirname(paths.output), { recursive: true, mode: 0o700 });
  const temporary = mkdtempSync(path.join(path.dirname(paths.output), '.nabda-backup-'));
  const temporarySql = path.join(temporary, 'backup.sql');
  let published = false;
  try {
    if (paths.source) exportLocal(paths.source, temporarySql);
    else wrangler(['d1', 'export', 'DB', '--remote', '--config', configPath, '--output', temporarySql]);
    if (!existsSync(temporarySql) || !statSync(temporarySql).size) throw new Error('Wrangler لم ينتج ملف SQL غير فارغ.');
    chmodSync(temporarySql, 0o600);
    publish(temporarySql, paths.output); published = true;
    const content = readFileSync(paths.output), sql = content.toString('utf8'), hash = sha(content);
    const expected = snapshotSql(sql);
    if (paths.source) compare(snapshotFile(localDatabase(paths.source, localId)), expected, 'المصدر المحلي مقابل ملف النسخة');
    assertEmptyTarget(paths.restore);
    mkdirSync(paths.restore, { recursive: true, mode: 0o700 });
    wrangler(['d1', 'execute', 'DB', '--local', '--persist-to', paths.restore, '--config', configPath, '--file', paths.output, '--yes', '--json']);
    compare(expected, snapshotFile(localDatabase(paths.restore, localId)), 'ملف النسخة مقابل الاستعادة المحلية');
    const manifest = { source: options['--source'], database: config.name, ...(options['--source'] === 'remote' ? { database_id: config.id } : {}), backup: paths.output, restore: paths.restore, sha256: hash, bytes: statSync(paths.output).size, timestamp: new Date().toISOString(), integrity: expected.integrity, foreign_key_check: expected.foreign_key_check, schema_sha256: expected.schema_sha256, tables: expected.tables, restore_verified: true, migration_permission: false, production_modified: false };
    writeFileSync(`${paths.output}.json`, `${JSON.stringify(manifest, null, 2)}\n`, { flag: 'wx', mode: 0o600 });
    console.log(JSON.stringify({ source: manifest.source, backup: manifest.backup, manifest: `${paths.output}.json`, restore: manifest.restore, sha256: hash, integrity: manifest.integrity, foreign_key_check: manifest.foreign_key_check, tables: Object.keys(manifest.tables).length, restore_verified: true, production_modified: false }, null, 2));
  } catch (error) {
    if (published) console.error(`تم حفظ النسخة عند ${paths.output}، لكن التحقق أو الاستعادة لم يكتمل؛ لا تنشئ migration.`);
    throw error;
  } finally { rmSync(temporary, { recursive: true, force: true }); }
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) main().catch((error) => { console.error(error.message); process.exitCode = 1; });
