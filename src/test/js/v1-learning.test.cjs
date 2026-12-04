const test = require('node:test');
const assert = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const {Script} = require('node:vm');

const html = readFileSync('src/main/resources/static/v1-learning.html', 'utf8');

test('V1 learning page has valid inline JavaScript and required controls', () => {
  const script = html.match(/<script>([\s\S]*?)<\/script>/)?.[1];
  assert.ok(script, 'missing inline script');
  assert.doesNotThrow(() => new Script(script));
  for (const id of ['goal', 'goal-text', 'goal-bar', 'plan', 'progress-text', 'fortnight',
                    'attempts', 'exams', 'concept', 'question', 'ai-answer', 'tutor-history']) {
    assert.ok(html.includes(`id="${id}"`), `missing element ${id}`);
  }
  assert.equal(script.includes('innerHTML'), false, 'dynamic data must be rendered as text');
});
