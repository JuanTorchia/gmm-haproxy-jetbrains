const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');
const { pathToFileURL } = require('node:url');
const { performance } = require('node:perf_hooks');

const ROOT = path.resolve(__dirname, '..');
const CACHE = path.join(ROOT, '.cache', 'haproxy-corpus');
const INDEX = path.join(CACHE, 'index.json');
const SERVER = path.join(ROOT, 'build', 'haproxy-server', 'extension', 'server', 'out', 'server.js');
const EXAMPLES = path.join(ROOT, 'examples');
const DIAGNOSTIC_TIMEOUT_MS = 30_000;
const STARTUP_BUDGET_MS = 1_000;
const LARGE_FILE_BUDGET_MS = 1_000;
const DEFAULT_HAPROXY_VERSION = '3.2';

function deferred() {
  let resolve;
  let reject;
  const promise = new Promise((resolvePromise, rejectPromise) => {
    resolve = resolvePromise;
    reject = rejectPromise;
  });
  return { promise, resolve, reject };
}

function withTimeout(promise, milliseconds, message) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error(message)), milliseconds);
    promise.then(
      (value) => { clearTimeout(timer); resolve(value); },
      (error) => { clearTimeout(timer); reject(error); },
    );
  });
}

class LspClient {
  constructor(server) {
    this.process = spawn(process.execPath, [server, '--stdio'], { stdio: ['pipe', 'pipe', 'pipe'] });
    this.buffer = Buffer.alloc(0);
    this.responses = new Map();
    this.diagnostics = new Map();
    this.stderr = '';
    this.exit = deferred();
    this.process.stdout.on('data', (chunk) => this.accept(chunk));
    this.process.stderr.on('data', (chunk) => { this.stderr += chunk.toString(); });
    this.process.on('exit', (code, signal) => this.exit.resolve({ code, signal }));
    this.process.on('error', (error) => this.exit.reject(error));
  }

  send(message) {
    const json = JSON.stringify({ jsonrpc: '2.0', ...message });
    this.process.stdin.write(`Content-Length: ${Buffer.byteLength(json)}\r\n\r\n${json}`);
  }

  request(id, method, params) {
    const result = deferred();
    this.responses.set(id, result);
    this.send({ id, method, params });
    return result.promise;
  }

  waitForDiagnostics(uri) {
    const existing = this.diagnostics.get(uri);
    if (existing) return Promise.resolve(existing.value);
    const result = deferred();
    this.diagnostics.set(uri, result);
    return result.promise;
  }

  accept(chunk) {
    this.buffer = Buffer.concat([this.buffer, chunk]);
    while (true) {
      const headerEnd = this.buffer.indexOf('\r\n\r\n');
      if (headerEnd === -1) return;
      const header = this.buffer.subarray(0, headerEnd).toString('ascii');
      const match = /^Content-Length:\s*(\d+)$/im.exec(header);
      if (!match) throw new Error(`Invalid LSP header: ${header}`);
      const length = Number(match[1]);
      const bodyStart = headerEnd + 4;
      if (this.buffer.length < bodyStart + length) return;
      const message = JSON.parse(this.buffer.subarray(bodyStart, bodyStart + length).toString('utf8'));
      this.buffer = this.buffer.subarray(bodyStart + length);
      this.handle(message);
    }
  }

  handle(message) {
    if (message.id !== undefined && (message.result !== undefined || message.error !== undefined)) {
      const response = this.responses.get(message.id);
      if (!response) return;
      this.responses.delete(message.id);
      if (message.error) response.reject(new Error(message.error.message));
      else response.resolve(message.result);
      return;
    }
    if (message.method === 'textDocument/publishDiagnostics') {
      const waiting = this.diagnostics.get(message.params.uri);
      if (waiting?.resolve) {
        this.diagnostics.set(message.params.uri, { value: message.params.diagnostics });
        waiting.resolve(message.params.diagnostics);
      } else {
        this.diagnostics.set(message.params.uri, { value: message.params.diagnostics });
      }
    }
  }

  async stop() {
    if (this.process.exitCode !== null) return;
    try {
      await withTimeout(this.request(99, 'shutdown', null), 2_000, 'Language server did not shut down');
      this.send({ method: 'exit', params: null });
      await withTimeout(this.exit.promise, 2_000, 'Language server did not exit');
    } catch {
      this.process.kill();
    }
  }
}

function readEntries() {
  const entries = JSON.parse(fs.readFileSync(INDEX, 'utf8'));
  const pinned = entries.filter((entry) => entry.kind !== 'vtc').length;
  if (pinned < 50 || pinned > 200) {
    throw new Error(`Expected 50-200 corpus files, found ${pinned}`);
  }
  // The server validates against its default HAProxy version, which is the one the reg-tests target.
  const regTests = entries.filter((entry) => entry.kind === 'vtc');
  if (regTests.length < 250 || regTests.some((entry) => entry.version !== DEFAULT_HAPROXY_VERSION)) {
    throw new Error(`Expected at least 250 HAProxy ${DEFAULT_HAPROXY_VERSION} reg-test configs, found ${regTests.length}`);
  }
  return entries.map((entry, index) => {
    const file = path.join(CACHE, entry.file);
    return {
      ...entry,
      index,
      uri: pathToFileURL(file).href,
      text: fs.readFileSync(file, 'utf8'),
      languageId: entry.kind === 'kubernetes' ? 'yaml' : 'haproxy',
    };
  });
}

function readExamples() {
  const specifications = [
    { file: 'production-ready.cfg', expected: [], noErrors: true },
    // Native ACME and the other HAProxy 3.2 keywords, at the default version 3.2.
    { file: 'acme-haproxy-3.2.cfg', expected: [], noErrors: true },
    { file: 'diagnostics.cfg', expected: ['reqrep', 'missing_backend', 'milliseconds'] },
    { file: 'tls-security.cfg', expected: ['TLSv1.0'] },
    { file: 'certificate-checks.cfg', expected: ['expired'] },
    { file: 'kubernetes-ingress.yaml', expected: ['haproxy-kubernetes-ingress-unknown-key'] },
  ];
  return specifications.map((specification) => {
    const file = path.join(EXAMPLES, specification.file);
    return {
      ...specification,
      uri: pathToFileURL(file).href,
      text: fs.readFileSync(file, 'utf8'),
      languageId: specification.file.endsWith('.yaml') ? 'yaml' : 'haproxy',
    };
  });
}

function openDocument(client, document) {
  client.send({
    method: 'textDocument/didOpen',
    params: {
      textDocument: {
        uri: document.uri,
        languageId: document.languageId,
        version: 1,
        text: document.text,
      },
    },
  });
}

async function checkQuoting(client) {
  // HAProxy 3.5 §2.2. The outline exposes two parsed server arguments, so use
  // the same words as synthetic names to check their decoded values over LSP.
  const words = [
    '%{+Q}o\\ %t\\ %s\\ %{-Q}r',
    '"%{+Q}o %t %s %{-Q}r"',
    "'%{+Q}o %t %s %{-Q}r'",
    '"%{+Q}o %t"\' %s %{-Q}r\'',
    '"%{+Q}o %t"\' %s\'\\ %{-Q}r',
  ];
  const lines = [
    'frontend f', '    default_backend b', '    log-format foo\\#bar', 'backend b',
    '    mode http', '    log-format end\\ ',
    '    server plain 127.0.0.1:80 # comment\\',
    '    server slash\\\\ 127.0.0.1:80#comment',
    ...words.map((word) => '    log-format ' + word),
    ...words.map((word) => '    server ' + word + ' 127.0.0.1:80'),
  ];
  const uri = pathToFileURL(path.join(CACHE, 'quoting.cfg')).href;
  const textDocument = { uri };
  openDocument(client, { uri, languageId: 'haproxy', text: lines.join('\n') });
  const definition = await client.request(3, 'textDocument/definition', {
    textDocument, position: { line: 1, character: 20 },
  });
  assert.deepEqual(definition, {
    uri, range: { start: { line: 3, character: 8 }, end: { line: 3, character: 9 } },
  });
  const references = await client.request(6, 'textDocument/references', {
    textDocument, position: definition.range.start, context: { includeDeclaration: false },
  });
  assert.deepEqual(references, [{
    uri, range: { start: { line: 1, character: 20 }, end: { line: 1, character: 21 } },
  }]);
  const symbols = await client.request(4, 'textDocument/documentSymbol', { textDocument });
  assert.deepEqual(symbols.map((symbol) => symbol.name), ['frontend f', 'backend b']);
  assert.deepEqual(symbols[1].children.map(({ name, detail }) => [name, detail]),
    ['plain', 'slash\\', ...words.map(() => '%{+Q}o %t %s %{-Q}r')]
      .map((name) => ['server ' + name, '127.0.0.1:80']));
  const edits = await client.request(5, 'textDocument/formatting', {
    textDocument, options: { tabSize: 4, insertSpaces: true },
  });
  assert.equal(edits[0]?.newText, lines.join('\n') + '\n');
  client.send({ method: 'textDocument/didClose', params: { textDocument } });
}

async function checkDynamicTargets(client) {
  const lines = [
    'defaults',
    '    mode http',
    '    timeout connect 5s',
    '    timeout client 30s',
    '    timeout server 30s',
    'frontend fe',
    '    bind :8080',
    '    use_backend %[var(txn.be)]',
    '    use_backend be_%[req.hdr(host),lower] if { path_beg /x }',
    '    use_backend "be_%[req.hdr(host),lower]" if { path_beg /y }',
    '    use_backend bk_%[str(app)]_v2 if { path_beg /z }',
    '    use_backend be_"${APP_ENV}" if { path_beg /e }',
    '    use_backend be_typo if { path_beg /missing }',
    '    default_backend be_app',
    'backend be_app',
    '    use-server srv_%[var(txn.slot)] if { path_beg /s }',
    '    use-server srv_"${SLOT}" if { path_beg /t }',
    '    server s1 127.0.0.1:8080',
  ];
  const uri = pathToFileURL(path.join(CACHE, 'dynamic-targets.cfg')).href;
  const textDocument = { uri };
  const pending = client.waitForDiagnostics(uri);
  openDocument(client, { uri, languageId: 'haproxy', text: lines.join('\n') });
  const diagnostics = await pending;
  const refDiags = diagnostics.filter((d) => d.message.includes('is referenced by'));
  assert.equal(refDiags.length, 1, `Expected only be_typo warning, got: ${JSON.stringify(refDiags)}`);
  assert.ok(refDiags[0].message.includes("'be_typo'"), `Unexpected diagnostic: ${refDiags[0].message}`);
  assert.equal(diagnostics.filter((d) => d.message.includes('is never referenced')).length, 0);
  const rename = await client.request(7, 'textDocument/rename', {
    textDocument, position: { line: 8, character: 20 }, newName: 'x',
  });
  assert.equal(rename, null);
  client.send({ method: 'textDocument/didClose', params: { textDocument } });
}

async function checkImplicitDefaultsAndTraces(client) {
  const lines = [
    'global',
    '    log stdout format raw local0',
    'traces',
    '    trace h1 sink stderr level developer start now',
    'defaults web',
    '    mode http',
    '    timeout connect 5s',
    '    timeout client 30s',
    '    timeout server 30s',
    'frontend fe',
    '    bind :8080',
    '    default_backend be_app',
    'backend be_app',
    '    server s1 127.0.0.1:8080',
  ];
  const uri = pathToFileURL(path.join(CACHE, 'implicit-defaults.cfg')).href;
  const textDocument = { uri };
  const pending = client.waitForDiagnostics(uri);
  openDocument(client, { uri, languageId: 'haproxy', text: lines.join('\n') });
  const diagnostics = await pending;
  const messages = diagnostics.map((d) => d.message).join('\n');
  assert.ok(!messages.includes("Defaults profile 'web' is never referenced"), `Unexpected diagnostic:\n${messages}`);
  assert.equal(diagnostics.filter((d) => d.range.start.line === 3).length, 0,
    `Unexpected trace diagnostic:\n${messages}`);
  client.send({ method: 'textDocument/didClose', params: { textDocument } });
}

async function checkIgnoredDirectives(client) {
  const lines = [
    'defaults',
    '    mode http',
    '    timeout connect 5s',
    '    timeout client 30s',
    '    timeout server 30s',
    'frontend fe',
    '    bind :8080',
    '    no log',
    '    balance roundrobin',
    '    server s0 127.0.0.1:8080',
    '    default_backend be_app',
    'backend be_app',
    '    no log',
    '    option httplog',
    '    timeout client 30s',
    '    unique-id-header X-Id',
    '    server s1 127.0.0.1:8080',
  ];
  const uri = pathToFileURL(path.join(CACHE, 'ignored-directives.cfg')).href;
  const textDocument = { uri };
  const pending = client.waitForDiagnostics(uri);
  openDocument(client, { uri, languageId: 'haproxy', text: lines.join('\n') });
  const found = (await pending).filter((d) => d.severity <= 2).map((d) => `${d.range.start.line}:${d.severity}`).sort();
  // Only `server` in a frontend stops HAProxy; the rest is ignored with a warning or accepted.
  assert.deepEqual(found, ['13:2', '14:2', '8:2', '9:1']);
  client.send({ method: 'textDocument/didClose', params: { textDocument } });
}

async function checkNames(client) {
  const lines = [
    'defaults',
    '    mode http',
    '    timeout connect 5s',
    '    timeout client 30s',
    '    timeout server 30s',
    'frontend app',
    '    bind :8080',
    '    http-request deny if METH_TRACE',
    '    use_backend api if is_api',
    '    default_backend app',
    'backend app',
    '    server s1 127.0.0.1:8080',
    '    server s1 127.0.0.1:8081',
    '.if defined(BLUE)',
    'backend api',
    '    server s1 127.0.0.1:8082',
    '.else',
    'backend api',
    '    server s1 127.0.0.1:8083',
    '.endif',
  ];
  const uri = pathToFileURL(path.join(CACHE, 'names.cfg')).href;
  const textDocument = { uri };
  const pending = client.waitForDiagnostics(uri);
  openDocument(client, { uri, languageId: 'haproxy', text: lines.join('\n') });
  const found = (await pending).filter((d) => d.severity <= 2).map((d) => `${d.range.start.line}:${d.severity}`).sort();
  // HAProxy 3.2 only warns about the shared name; `is_api` and the second `s1` stop it.
  assert.deepEqual(found, ['10:2', '12:1', '8:1']);
  client.send({ method: 'textDocument/didClose', params: { textDocument } });
}

async function checkRename(client) {
  const files = {
    'rename/fe.cfg': [
      'frontend fe',
      '    bind :8080',
      '    http-request track-sc0 src table st_abuse',
      '    http-request deny if { sc_http_req_rate(0,st_abuse) gt 50 }',
      '    use_backend API if { path_beg /v2 }',
      '    default_backend api',
    ],
    'rename/be.cfg': [
      'backend api',
      '    server s1 127.0.0.1:8080',
      'backend API',
      '    server s1 127.0.0.1:8081 track api/s1',
      'backend st_abuse',
      '    stick-table type ip size 1k store http_req_rate(10s)',
    ],
  };
  const uris = Object.keys(files).map((file) => pathToFileURL(path.join(CACHE, file)).href);
  Object.values(files).forEach((lines, i) =>
    openDocument(client, { uri: uris[i], languageId: 'haproxy', text: lines.join('\n') }));
  const rename = async (id, line, newName) => {
    const edit = await client.request(id, 'textDocument/rename', {
      textDocument: { uri: uris[1] }, position: { line, character: 9 }, newName,
    });
    return uris.map((uri) => (edit.changes[uri] ?? []).map((e) => `${e.range.start.line}:${e.range.start.character}`));
  };
  // References in the other file and `backend/server` follow; `API` is another backend.
  assert.deepEqual(await rename(8, 0, 'api_v2'), [['5:20'], ['0:8', '3:35']]);
  assert.deepEqual(await rename(9, 4, 'st_new'), [['2:37', '3:46'], ['4:8']]);
  await assert.rejects(rename(10, 0, 'API'), /already exists/);
  uris.forEach((uri) => client.send({ method: 'textDocument/didClose', params: { textDocument: { uri } } }));
}

async function checkQuickFixes(client) {
  const lines = [
    'global',
    '    ssl-default-bind-options ssl-min-ver TLSv1.0',
    'defaults',
    '    mode http',
    '    no option forceclose # legacy',
    '    redispatch',
    'frontend fe',
    '    bind :8443 ssl crt site.pem ssl-max-ver TLSv1.1',
    '    bind :8444 ssl crt site.pem force-tlsv11',
    '    bind :8080 \\',
    '        maxconn 10',
  ];
  const uri = pathToFileURL(path.join(CACHE, 'quick-fixes.cfg')).href;
  const textDocument = { uri };
  const pending = client.waitForDiagnostics(uri);
  openDocument(client, { uri, languageId: 'haproxy', text: lines.join('\n') });
  const diagnostics = await pending;
  const fixAt = async (id, line) => {
    const onLine = diagnostics.filter((d) => d.range.start.line === line && (d.code === 'tls-weak-protocol' || !d.code));
    const actions = await client.request(id, 'textDocument/codeAction', {
      textDocument, range: onLine[0].range, context: { diagnostics: onLine },
    });
    return actions.flatMap((a) => a.edit.changes[uri]).map(({ range, newText }) =>
      lines[line].slice(0, range.start.character) + newText + lines[line].slice(range.end.character));
  };
  // The global minimum also reaches the listener limited to TLSv1.1, which would not start.
  assert.deepEqual(await fixAt(11, 1), []);
  assert.ok(diagnostics.some((d) => d.range.start.line === 1 && d.message.includes("'ssl-max-ver TLSv1.1' on line 8")));
  assert.deepEqual(await fixAt(12, 8), ['    bind :8444 ssl crt site.pem ssl-min-ver TLSv1.2']);
  assert.deepEqual(await fixAt(13, 4), ['    no option httpclose # legacy']);
  assert.deepEqual(await fixAt(14, 5), ['    option redispatch']);
  const errors = diagnostics.filter((d) => d.severity === 1 && d.range.start.line >= 9);
  assert.ok(errors[0]?.range.start.line === 9 && errors[0].message.includes('does not continue a line'), JSON.stringify(errors));
  client.send({ method: 'textDocument/didClose', params: { textDocument } });
}

async function checkDefaultsMode(client) {
  const lines = [
    'defaults',
    '    mode http',
    'frontend web',
    '    bind :8080',
    '    http-request deny',
    'defaults',
    '    mode tcp',
    'frontend db',
    '    bind :5432',
    '    tcp-request content accept',
  ];
  const uri = pathToFileURL(path.join(CACHE, 'defaults-mode.cfg')).href;
  const textDocument = { uri };
  const pending = client.waitForDiagnostics(uri);
  openDocument(client, { uri, languageId: 'haproxy', text: lines.join('\n') });
  const diagnostics = await pending;
  const messages = diagnostics.map((d) => d.message).join('\n');
  assert.ok(!/ requires (HTTP|TCP) mode /.test(messages), `Unexpected mode diagnostic:\n${messages}`);
  client.send({ method: 'textDocument/didClose', params: { textDocument } });
}

async function checkTimeoutsDeprecationsAndRegions(client) {
  const lines = [
    'global',
    '    tune.ssl.default-dh-param 2048',
    '# region defaults',
    'defaults',
    '    mode http',
    '    timeout connect 5000',
    '    timeout client  50000',
    '    timeout server  50000',
    '# endregion',
    'backend web',
    '    option httpclose',
    '    errorloc 503 https://example.com/down',
    '    server s1 127.0.0.1:8080',
  ];
  const uri = pathToFileURL(path.join(CACHE, 'robustness-0152.cfg')).href;
  const textDocument = { uri };
  const pending = client.waitForDiagnostics(uri);
  openDocument(client, { uri, languageId: 'haproxy', text: lines.join('\n') });
  const diagnostics = await pending;
  const messages = diagnostics.map((d) => d.message).join('\n');
  assert.ok(!/milliseconds|is deprecated since/.test(messages), `Unexpected timeout or deprecation diagnostic:\n${messages}`);
  const folds = await client.request(8, 'textDocument/foldingRange', { textDocument });
  assert.ok(folds.some((f) => f.startLine === 2 && f.endLine === 8 && f.kind === 'region'), 'Region comments did not fold');
  client.send({ method: 'textDocument/didClose', params: { textDocument } });
}

async function checkRemovedKeywordsAndDataPlaneApi(client) {
  const lines = [
    'global',
    '    nbproc 2',
    '    tune.stick-counters 6',
    'frontend fe',
    '    mode tcp',
    '    bind :80',
    '    option httpclose',
    '    tcp-request content track-sc5 src',
    'backend be',
    '    mode http',
    '    option forceclose',
    '    bind-process 1',
    '    http-after-response del-acl(map.lst) %[src]',
    '    server s1 127.0.0.1:8080',
    // Accepted by HAProxy but missing from its manual.
    'global',
    '    tune.vars.check-max-size 4096',
  ];
  const uri = pathToFileURL(path.join(CACHE, 'robustness-0153.cfg')).href;
  const textDocument = { uri };
  const pending = client.waitForDiagnostics(uri);
  openDocument(client, { uri, languageId: 'haproxy', text: lines.join('\n') });
  const diagnostics = await pending;
  const errors = diagnostics.filter((d) => d.severity === 1).map((d) => `${d.range.start.line}: ${d.message}`);
  const removed = [
    [1, "'nbproc' was removed in HAProxy 2.5"],
    [10, "'option forceclose' was removed in HAProxy 2.5"],
    [11, "'bind-process' was removed in HAProxy 2.7"],
  ];
  removed.forEach(([line, fragment]) => {
    assert.ok(errors.some((e) => e.startsWith(`${line}: ${fragment}`)), `Missing removal error '${fragment}':\n${errors.join('\n')}`);
  });
  assert.equal(errors.length, removed.length, `Unexpected errors:\n${errors.join('\n')}`);
  assert.ok(
    diagnostics.some((d) => d.severity === 2 && d.range.start.line === 6 && /ignored in TCP mode/.test(d.message)),
    'option httpclose in a TCP frontend should be a warning',
  );
  client.send({ method: 'textDocument/didClose', params: { textDocument } });
}

async function main() {
  if (!fs.existsSync(SERVER)) throw new Error(`Bundled language server not found: ${SERVER}`);
  const entries = readEntries();
  const examples = readExamples();
  const client = new LspClient(SERVER);
  try {
    const startupStarted = performance.now();
    await withTimeout(client.request(1, 'initialize', {
      processId: process.pid,
      rootUri: pathToFileURL(ROOT).href,
      capabilities: {},
      workspaceFolders: [{ uri: pathToFileURL(ROOT).href, name: 'gmm-haproxy-jetbrains' }],
    }), 5_000, 'Language server did not initialize');
    const startupElapsed = performance.now() - startupStarted;
    if (startupElapsed >= STARTUP_BUDGET_MS) {
      throw new Error(`Language server startup took ${startupElapsed.toFixed(1)} ms (budget ${STARTUP_BUDGET_MS} ms)`);
    }
    client.send({ method: 'initialized', params: {} });

    await withTimeout(checkQuoting(client), 5_000, 'Quoting and navigation checks timed out');
    await withTimeout(checkDynamicTargets(client), 5_000, 'Dynamic target reference checks timed out');
    await withTimeout(checkImplicitDefaultsAndTraces(client), 5_000, 'Implicit defaults and traces checks timed out');
    await withTimeout(checkIgnoredDirectives(client), 5_000, 'Ignored directive checks timed out');
    await withTimeout(checkNames(client), 5_000, 'Name checks timed out');
    await withTimeout(checkRename(client), 5_000, 'Rename checks timed out');
    await withTimeout(checkQuickFixes(client), 5_000, 'Quick fix checks timed out');
    await withTimeout(checkDefaultsMode(client), 5_000, 'Defaults mode checks timed out');
    await withTimeout(
      checkTimeoutsDeprecationsAndRegions(client),
      5_000,
      'Timeout, deprecation and region folding checks timed out',
    );
    await withTimeout(
      checkRemovedKeywordsAndDataPlaneApi(client),
      5_000,
      'Removed keyword and Data Plane API checks timed out',
    );

    const examplePending = examples.map((example) => client.waitForDiagnostics(example.uri));
    examples.forEach((example) => openDocument(client, example));
    const exampleResults = await withTimeout(
      Promise.all(examplePending),
      DIAGNOSTIC_TIMEOUT_MS,
      `Language server did not diagnose all ${examples.length} examples`,
    );
    examples.forEach((example, index) => {
      const diagnostics = exampleResults[index];
      if (example.noErrors && diagnostics.some((diagnostic) => diagnostic.severity === 1)) {
        throw new Error(`${example.file} has unexpected errors: ${diagnostics.map((item) => item.message).join('; ')}`);
      }
      const searchable = diagnostics.map((diagnostic) => `${diagnostic.code || ''} ${diagnostic.message}`).join('\n');
      example.expected.forEach((fragment) => {
        if (!searchable.toLowerCase().includes(fragment.toLowerCase())) {
          throw new Error(`${example.file} did not report ${fragment}; got:\n${searchable}`);
        }
      });
    });
    examples.forEach((example) => client.send({
      method: 'textDocument/didClose', params: { textDocument: { uri: example.uri } },
    }));

    const pending = entries.map((entry) => client.waitForDiagnostics(entry.uri));
    entries.forEach((entry) => openDocument(client, entry));
    const results = await withTimeout(
      Promise.all(pending),
      DIAGNOSTIC_TIMEOUT_MS,
      `Language server did not diagnose all ${entries.length} corpus files`,
    );
    const failures = [];
    entries.forEach((entry, index) => {
      if (entry.kind === 'kubernetes' || entry.knownInvalid) return;
      const errors = results[index].filter((diagnostic) => diagnostic.severity === 1);
      if (errors.length) failures.push(`${entry.repository}/${entry.path}: ${errors.map((error) => error.message).join('; ')}`);
    });
    if (failures.length) throw new Error(`Unexpected corpus errors:\n${failures.join('\n')}`);

    entries.forEach((entry) => client.send({
      method: 'textDocument/didClose', params: { textDocument: { uri: entry.uri } },
    }));
    // A request is an in-protocol barrier: the server has processed every close before replying.
    await client.request(2, 'textDocument/documentSymbol', {
      textDocument: { uri: entries[0].uri },
    });
    const samples = entries.filter((entry) => entry.kind === 'haproxy').map((entry) => entry.text);
    let largeLines = samples.join('\n').split('\n');
    while (largeLines.length <= 5_000) largeLines = largeLines.concat(largeLines);
    const largeText = largeLines.slice(0, 5_001).join('\n');
    const largeDocument = {
      uri: pathToFileURL(path.join(CACHE, 'large-corpus.cfg')).href,
      languageId: 'haproxy',
      text: largeText,
    };
    const largeDiagnostics = client.waitForDiagnostics(largeDocument.uri);
    const largeStarted = performance.now();
    openDocument(client, largeDocument);
    await withTimeout(largeDiagnostics, 5_000, 'Language server did not diagnose the 5,000-line file');
    const largeElapsed = performance.now() - largeStarted;
    if (largeElapsed >= LARGE_FILE_BUDGET_MS) {
      throw new Error(`5,000-line LSP validation took ${largeElapsed.toFixed(1)} ms (budget ${LARGE_FILE_BUDGET_MS} ms)`);
    }

    const count = (kind) => entries.filter((entry) => entry.kind === kind).length;
    console.log(
      `LSP corpus passed: ${examples.length} documented examples, ${count('haproxy')} HAProxy configs, ` +
      `${count('vtc')} HAProxy reg-test configs, ${count('kubernetes')} Kubernetes manifests; ` +
      `startup ${startupElapsed.toFixed(1)} ms; 5,000-line diagnostics ${largeElapsed.toFixed(1)} ms.`,
    );
  } catch (error) {
    if (client.stderr.trim()) console.error(`Language server stderr:\n${client.stderr.trim()}`);
    throw error;
  } finally {
    await client.stop();
  }
}

main().catch((error) => {
  console.error(error instanceof Error ? error.stack : String(error));
  process.exitCode = 1;
});
