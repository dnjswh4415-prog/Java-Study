const test = require('node:test');
const assert = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const {Script} = require('node:vm');
const source = readFileSync('src/main/resources/static/recall.js', 'utf8');
const html = readFileSync('src/main/resources/static/recall.html', 'utf8');
const settle = () => new Promise(resolve => setImmediate(resolve));
const open = {id: 42, questionId: 1001, topicTitle: 'Java', title: '리소스', prompt: '설명하세요',
  version: 'v1', status: 'OPEN', answer: null, feedback: null, limitation: '자기평가만'};
const answered = {...open, status: 'ANSWERED', answer: '<img src=x onerror=alert(1)>',
  feedback: {referenceAnswer: '내부 답안 <script>evil()</script>', rubric: '① 직접 점검', practiceQuestionId: 106, assessmentType: 'SELF'}};
const assessed = {...answered, status: 'ASSESSED', selfRating: 'GOOD', nextReviewAt: '2026-12-06T10:00:00', scheduleChanged: false};
function boot(search = '', handler = () => answered) {
  const nodes = new Map(); const created = []; const calls = []; const paths = [];
  function node(tag = '') { return {tag, children: [], listeners: {}, dataset: {}, disabled: false,
    hidden: false, value: '', textContent: '',
    append(...items) { this.children.push(...items); }, replaceChildren(...items) {this.children = [...items];},
    removeAttribute(key) {delete this[key];}, addEventListener(type, fn) {this.listeners[type] = fn;}}; }
  const ratings = ['AGAIN','HARD','GOOD'].map(rating => {const n=node('button');n.dataset.rating=rating;return n;});
  const document = {
    getElementById(id) {if (!nodes.has(id)) nodes.set(id,node(id === 'answer' ? 'textarea' : ['submit','refresh','reload-session'].includes(id) ? 'button' : ''));return nodes.get(id);},
    createElement(tag) {const n=node(tag);created.push(n);return n;},
    querySelectorAll(selector) {return selector === '[data-rating]' ? ratings : [...nodes.values(),...created,...ratings].filter(n=>n.tag==='button');}
  };
  new Script(source).runInNewContext({document, URLSearchParams, encodeURIComponent,
    window: {location: {search}, history: {replaceState:(_a,_b,path)=>paths.push(path)}},
    fetch: async (path, options) => {
      calls.push({path,method:options?.method || 'GET',body:options?.body});
      if (path === '/api/recall/questions') return {ok:true,json:async()=>[{id:1001,topicTitle:'Java',title:'문제',category:'NEW'}]};
      if (path === '/api/recall/sessions?limit=20') return {ok:true,json:async()=>[{id:42,title:'기록',status:'ANSWERED',createdAt:'today'}]};
      const response = handler(path,options);
      return response?.ok === false ? response : {ok:true,json:async()=>response};
    }});
  return {nodes,calls,paths,ratings};
}

test('page and script are valid, use text rendering, and have no embedded reference answers', () => {
  assert.doesNotThrow(()=>new Script(source));
  assert.ok(html.includes('src="/recall.js"'));
  assert.equal(source.includes('innerHTML'),false);
  assert.equal(html.includes('referenceAnswer'),false);
  assert.equal(html.includes('type="radio"'),false);
  assert.match(html,/자기평가/);
  assert.match(html,/객관식 20문제/);
});

test('loading the page only reads lists and never starts a session or calls AI', async () => {
  const app=boot();await settle();
  assert.deepEqual(app.calls.map(c=>c.path).sort(),['/api/recall/questions','/api/recall/sessions?limit=20']);
  assert.ok(app.calls.every(c=>c.method==='GET'));
  assert.equal(app.nodes.get('history').children[0].children[0].href,'/recall.html?id=42');
});

test('malformed or unsafe history ids make no request', async () => {
  for(const id of ['no','0','-1','1.5','9007199254740992']) {
    const app=boot('?id='+id);await settle();assert.equal(app.calls.length,0);
    assert.equal(app.nodes.get('message').textContent,'잘못된 인출 기록 번호입니다.');
  }
});

test('exact history record opens read-only answer and renders untrusted content as literal text', async () => {
  const app=boot('?id=42');await settle();
  assert.equal(app.calls[0].path,'/api/recall/sessions/42');
  assert.equal(app.nodes.get('answer').value,answered.answer);
  assert.equal(app.nodes.get('answer').disabled,true);
  assert.equal(app.nodes.get('submit').disabled,true);
  assert.equal(app.nodes.get('reference').textContent,answered.feedback.referenceAnswer);
  assert.equal(app.nodes.get('practice').href,'/?practice=106');
  assert.equal(app.nodes.get('assessment').hidden,false);
  assert.deepEqual(app.paths,['/recall.html?id=42']);
});

test('opening an unanswered record clears previous reference text and link', async () => {
  const app=boot('?id=42',(_path,opts)=>opts?.method==='POST'?{...open,id:43}:answered);await settle();
  await app.nodes.get('questions').children[0].children[0].listeners.click();
  assert.equal(app.nodes.get('reference').textContent,'');
  assert.equal(app.nodes.get('rubric').textContent,'');
  assert.equal(app.nodes.get('feedback').hidden,true);
  assert.equal(app.nodes.get('practice').href,undefined);
  assert.equal(app.nodes.get('answer').disabled,false);
  assert.equal(app.nodes.get('submit').disabled,false);
});

test('blank answer is blocked and submission reveals feedback only after server saves it', async () => {
  const app=boot('?id=42',(_path,opts)=>opts?.method==='POST'?answered:open);await settle();
  app.nodes.get('answer').value='  ';
  await app.nodes.get('answer-form').listeners.submit({preventDefault(){}});
  assert.equal(app.calls.filter(c=>c.method==='POST').length,0);
  app.nodes.get('answer').value='내가 쓴 설명';
  await app.nodes.get('answer-form').listeners.submit({preventDefault(){}});
  assert.deepEqual(JSON.parse(app.calls.find(c=>c.method==='POST').body),{answer:'내가 쓴 설명'});
  assert.equal(app.nodes.get('feedback').hidden,false);
  assert.equal(app.nodes.get('submit').disabled,true);
});

test('assessment is explicit, one-shot in UI, and early review preservation is labelled', async () => {
  const app=boot('?id=42',(_path,opts)=>opts?.method==='POST'?assessed:answered);await settle();
  assert.equal(app.calls.filter(c=>c.method==='POST').length,0);
  await app.ratings[2].listeners.click();
  assert.deepEqual(JSON.parse(app.calls.find(c=>c.method==='POST').body),{rating:'GOOD'});
  assert.equal(app.nodes.get('assessment').hidden,true);
  assert.match(app.nodes.get('outcome').textContent,/기존 일정·연속 횟수 유지/);
  await app.ratings[2].listeners.click();
  assert.equal(app.calls.filter(c=>c.method==='POST').length,1);
});

test('an in-flight answer cannot send a second concurrent POST', async () => {
  let release;
  const app=boot('?id=42',(_path,opts)=>opts?.method==='POST'
    ? new Promise(resolve=>{release=resolve;}) : open);
  await settle();
  app.nodes.get('answer').value='중복 제출되지 않아야 하는 답변';
  const first=app.nodes.get('answer-form').listeners.submit({preventDefault(){}});
  const second=app.nodes.get('answer-form').listeners.submit({preventDefault(){}});
  assert.equal(app.calls.filter(c=>c.method==='POST').length,1);
  assert.equal(app.nodes.get('submit').disabled,true);
  release(answered);
  await Promise.all([first,second]);
  assert.equal(app.nodes.get('submit').disabled,true);
  assert.equal(app.nodes.get('feedback').hidden,false);
});

test('a missing history record reports 404 without creating a substitute session', async () => {
  const app=boot('?id=999',()=>({ok:false,status:404}));
  await settle();
  assert.deepEqual(app.calls.map(c=>[c.path,c.method]),[['/api/recall/sessions/999','GET']]);
  assert.match(app.nodes.get('message').textContent,/404/);
  assert.equal(app.paths.length,0);
});

test('failed save retains draft; reload checks server state without resubmission', async () => {
  let saved=false;
  const app=boot('?id=42',(_path,opts)=>{
    if(opts?.method==='POST') {saved=true;return {ok:false,status:409};}
    return saved?answered:open;
  });await settle();
  app.nodes.get('answer').value='사라지면 안 되는 답변';
  await app.nodes.get('answer-form').listeners.submit({preventDefault(){}});
  assert.equal(app.nodes.get('answer').value,'사라지면 안 되는 답변');
  assert.match(app.nodes.get('message').textContent,/409/);
  await app.nodes.get('reload-session').listeners.click();
  assert.equal(app.nodes.get('answer').disabled,true);
  assert.equal(app.calls.filter(c=>c.method==='POST').length,1);
});


test('concept deep link only narrows the safe list and requires an explicit start', async () => {
  const app=boot('?questionId=1001');await settle();
  assert.equal(app.calls.length,2);
  assert.ok(app.calls.every(c=>c.method==='GET'));
  assert.equal(app.nodes.get('questions').children.length,1);
  const absent=boot('?questionId=9999');await settle();
  assert.equal(absent.nodes.get('questions').children.length,0);
  assert.match(absent.nodes.get('message').textContent,/찾을 수 없습니다/);
  assert.ok(absent.calls.every(c=>c.method==='GET'));
});

test('invalid concept ids or conflicting record/concept queries cause no request', async () => {
  for(const query of ['?questionId=0','?questionId=-1','?questionId=no','?questionId=9007199254740992','?id=42&questionId=1001']) {
    const app=boot(query);await settle();assert.equal(app.calls.length,0);
  }
});

test('editorial level and exposure snapshots distinguish new records from missing old metadata', async () => {
  const old=boot('?id=42');await settle();
  assert.match(old.nodes.get('version').textContent,/분류 기록 없음/);
  assert.match(old.nodes.get('version').textContent,/노출: 기록 없음/);
  const recent=boot('?id=42',()=>({...answered,difficulty:'APPLICATION',previousExposures:0}));await settle();
  assert.match(recent.nodes.get('version').textContent,/편집 분류: 적용/);
  assert.match(recent.nodes.get('version').textContent,/노출: 0회/);
});
