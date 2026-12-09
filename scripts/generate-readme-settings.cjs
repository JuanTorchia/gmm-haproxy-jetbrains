const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '..');
const readmePath = path.join(root, 'README.md');
const settingsPath = path.join(root, 'src/main/kotlin/net/gmmhub/haproxy/HaproxySettings.kt');
const start = '<!-- settings:start -->';
const end = '<!-- settings:end -->';

const source = fs.readFileSync(settingsPath, 'utf8');
const readme = fs.readFileSync(readmePath, 'utf8');
const match = /const val DEFAULT_VERSION = "([^"]+)"/.exec(source);
if (!match) throw new Error('Could not find DEFAULT_VERSION in HaproxySettings.kt');

const booleanDefault = (name) => {
  const property = new RegExp(`var ${name} by property\\((true|false)\\)`).exec(source);
  if (!property) throw new Error(`Could not find ${name} in HaproxySettings.kt`);
  return property[1] === 'true' ? 'on' : 'off';
};

const rows = [
  ['This project: HAProxy version', 'same as all projects', 'Overrides the version for the current project. Stored in `.idea/haproxy.xml`.'],
  ['HAProxy version', match[1], 'Version used to decide which directives exist or are deprecated.'],
  ['Node.js executable', 'empty', 'Path to `node`. Empty means `node` from `PATH`.'],
  ['Validate HAProxy files', booleanDefault('validationEnabled'), 'Errors, warnings and lint findings while editing.'],
  ['Report missing acl -f and map files', booleanDefault('reportMissingFiles'), 'Turn off when those files only exist on the load balancer.'],
  ['Check TLS settings against the Mozilla profile', `${booleanDefault('tlsLintEnabled')}, intermediate`, 'TLS lint; `modern` allows only TLSv1.3.'],
  ['Complete directives and options', booleanDefault('completionEnabled'), 'Completion from the language server (live templates stay available).'],
];
const table = [
  '| Setting | Default | Description |',
  '|---|---|---|',
  ...rows.map((row) => `| ${row.join(' | ')} |`),
].join('\n');
const generated = `${start}\n${table}\n${end}`;
const next = readme.replace(new RegExp(`${start}[\\s\\S]*?${end}`), generated);
if (next === readme && !readme.includes(start)) throw new Error('README settings markers are missing');

if (process.argv.includes('--check')) {
  if (next !== readme) {
    console.error('README settings table is stale. Run: node scripts/generate-readme-settings.cjs');
    process.exitCode = 1;
  }
} else {
  fs.writeFileSync(readmePath, next);
}
