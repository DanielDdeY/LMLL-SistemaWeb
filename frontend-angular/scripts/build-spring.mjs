import { createHash } from 'node:crypto';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const app = path.resolve(root, '../proyectomdweb');
const offline = process.argv.includes('--offline=true');
const childEnv = { ...process.env };
for (const key of Object.keys(childEnv)) {
  if (/^(DB_|MYSQL_|JWT_|PAYU_|DEMO_|INIT_ADMIN_|MAIL_|DNI_|RUC_|FX_|GOOGLE_|SPRING_)/i.test(key)) delete childEnv[key];
}
function npm(args) {
  const windows = process.platform === 'win32';
  const result = spawnSync(windows ? (process.env.ComSpec || 'cmd.exe') : 'npm',
    windows ? ['/d', '/s', '/c', 'npm.cmd', ...args] : args,
    { cwd: root, env: childEnv, stdio: 'inherit', windowsHide: true });
  if (result.error || result.status !== 0) {
    throw new Error('No se pudo completar npm ' + args[0] + (result.error ? ' (' + result.error.code + ')' : ''));
  }
}
npm(['ci', '--no-audit', '--no-fund', ...(offline ? ['--offline'] : ['--prefer-offline'])]);
npm(['run', 'build']);
const output = path.resolve(app, 'target/generated-resources/frontend/static/ui');
const canonicalApp = fs.realpathSync(app);
fs.mkdirSync(path.dirname(output), { recursive: true });
const canonicalParent = fs.realpathSync(path.dirname(output));
const relative = path.relative(canonicalApp, canonicalParent);
if (relative.startsWith('..') || path.isAbsolute(relative) || (fs.existsSync(output) && fs.lstatSync(output).isSymbolicLink())) {
  throw new Error('La salida no está dentro del módulo de trabajo');
}
const compiled = path.resolve(app, 'target/classes/static/ui');
if (fs.existsSync(compiled)) {
  const compiledRelative = path.relative(canonicalApp, fs.realpathSync(path.dirname(compiled)));
  if (compiledRelative.startsWith('..') || path.isAbsolute(compiledRelative) || fs.lstatSync(compiled).isSymbolicLink()) {
    throw new Error('La salida compilada no está dentro del módulo de trabajo');
  }
  fs.rmSync(compiled, { recursive: true, force: true });
}
fs.rmSync(output, { recursive: true, force: true });
fs.cpSync(path.join(root, 'dist/frontend-angular/browser'), output, { recursive: true });
fs.copyFileSync(path.join(root, 'dist/frontend-angular/3rdpartylicenses.txt'), path.join(output, '3rdpartylicenses.txt'));
const vendor = path.join(output, 'licenses');
fs.mkdirSync(vendor, { recursive: true });
for (const name of ['bootstrap', 'bootstrap-icons', '@fontsource/dm-sans', '@fontsource/cormorant-garamond']) {
  const folder = path.join(root, 'node_modules', name);
  for (const file of fs.readdirSync(folder).filter(f => /^(license|ofl|copyright)/i.test(f))) {
    const source = path.join(folder, file);
    if (fs.statSync(source).isFile()) fs.copyFileSync(source, path.join(vendor, name.replaceAll('/', '-') + '-' + file));
  }
}
const files = [];
function walk(folder) {
  for (const item of fs.readdirSync(folder, { withFileTypes: true })) {
    const file = path.join(folder, item.name);
    if (item.isSymbolicLink()) throw new Error('Enlace inesperado en los recursos de interfaz');
    if (item.isDirectory()) walk(file);
    else if (!item.name.endsWith('.spec.ts') && item.name !== 'test-setup.ts') files.push(file);
  }
}
walk(path.join(root, 'src'));
walk(path.join(root, 'public'));
for (const file of ['package.json', 'package-lock.json', 'angular.json', 'tsconfig.json', 'tsconfig.app.json']) files.push(path.join(root, file));
const hash = createHash('sha256');
for (const file of files.sort((a,b) => path.relative(root,a).replaceAll('\\','/').localeCompare(path.relative(root,b).replaceAll('\\','/'), 'en'))) {
  hash.update(path.relative(root, file).replaceAll('\\', '/') + '\n');
  hash.update(fs.readFileSync(file));
}
fs.writeFileSync(path.join(output, 'build-info.json'), JSON.stringify({ sourceHash: hash.digest('hex'), files: files.length }, null, 2));
console.log('Interfaz Angular copiada a los recursos generados del JAR.');
