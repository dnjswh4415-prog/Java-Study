const test = require('node:test');
const assert = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const {Script} = require('node:vm');

const html = readFileSync('src/main/resources/static/v1-learning.html', 'utf8');
const diagnostic = readFileSync('src/main/resources/static/diagnostic.html', 'utf8');
const inline = source => source.match(/<script>([\s\S]*?)<\/script>/)?.[1];

test('V1 learning page has valid inline JavaScript, individual exam links and required controls', () => {
  const script = inline(html);
  assert.ok(script, 'missing inline script');
  assert.doesNotThrow(() => new Script(script));
  for (const id of ['goal', 'goal-text', 'goal-bar', 'plan', 'progress-text', 'fortnight',
                    'attempts', 'exams', 'concept', 'question', 'ai-answer', 'tutor-history']) {
    assert.ok(html.includes(`id="${id}"`), `missing element ${id}`);
  }
  assert.match(script, /`\/diagnostic\.html\?id=\$\{encodeURIComponent\(e\.id\)\}`/);
  assert.equal(script.includes('innerHTML'), false, 'dynamic data must be rendered as text');
});

function bootDiagnostic(search, response = {id: 42, completed: true, questions: [], feedback: [],
  correctCount: 0, limitation: '활동 기록'}) {
  const nodes = new Map();
  const calls = [];
  const navigations = [];
  const storage = new Map([['studyCoachDiagnosticSession', '99']]);
  function node() { return {style: {}, listeners: {}, append() {}, replaceChildren() {},
    addEventListener(type, cb) { this.listeners[type] = cb; }, setAttribute() {}}; }
  const document = {getElementById(id) { if (!nodes.has(id)) nodes.set(id, node()); return nodes.get(id); },
    createElement: node, createTextNode: text => ({text})};
  const context = {document, localStorage: {
    getItem: key => storage.get(key) || null,
    setItem: (key, value) => storage.set(key, value),
    removeItem: key => storage.delete(key)
  }, window: {location: {search}, history: {replaceState: (_a, _b, path) => navigations.push(path)}},
  URLSearchParams, encodeURIComponent,
  fetch: async (path, options) => {
    calls.push({path, method: options?.method || 'GET'});
    return {ok: true, json: async () => options?.method === 'POST'
      ? {id: 100, completed: false, questions: [], feedback: [], limitation: ''} : response};
  }};
  new Script(inline(diagnostic)).runInNewContext(context);
  return {nodes, calls, navigations, storage};
}

const settle = () => new Promise(resolve => setImmediate(resolve));

test('a history link reopens that exact exam even when localStorage points to another one', async () => {
  const app = bootDiagnostic('?id=42');
  await settle();
  assert.deepEqual(app.calls, [{path: '/api/diagnostics/42', method: 'GET'}]);
  assert.equal(app.storage.get('studyCoachDiagnosticSession'), '99');
  assert.equal(app.nodes.get('result').hidden, false);
  await app.nodes.get('start').listeners.click();
  assert.deepEqual(app.navigations, ['/diagnostic.html']);
  assert.equal(app.storage.get('studyCoachDiagnosticSession'), '100');
  assert.equal(app.nodes.get('exam').hidden, false);
});

test('a malformed history link cannot silently reopen the wrong saved exam', async () => {
  const app = bootDiagnostic('?id=not-a-number');
  await settle();
  assert.equal(app.calls.length, 0);
  assert.equal(app.nodes.get('message').textContent, '잘못된 진단 번호입니다.');
  assert.equal(app.storage.get('studyCoachDiagnosticSession'), '99');
});
