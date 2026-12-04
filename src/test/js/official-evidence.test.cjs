const test = require('node:test');
const assert = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const {Script} = require('node:vm');
const source = readFileSync('src/main/resources/static/official-evidence.js', 'utf8');
const html = readFileSync('src/main/resources/static/official-evidence.html', 'utf8');
const settle = () => new Promise(resolve => setImmediate(resolve));
const metadata = {sourceId:'JAVA21-LIST',title:'List <img onerror=evil()>',documentVersion:'Java SE 21',versionNote:'선택 발췌',sourceUrl:'https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/List.html#unmodifiable',retrievedOn:'2026-12-04',attribution:'Oracle',excerptCount:1};
const catalog = {corpusVersion:'test-1',sources:[metadata],excerptCount:1,limitation:'전체 RAG 아님'};
const result = (query='List.of', url=metadata.sourceUrl) => ({query,corpusVersion:'test-1',totalMatches:1,answerGenerated:false,explanationAllowed:true,scopeNotice:'',limitation:'키워드 일치일 뿐',items:[{...metadata,excerptId:'JAVA21-LIST-P1',section:'Lists',locator:'first paragraph',quote:'<script>not executed</script>',matchedKeywords:['list.of'],textSha256:'abc',sourceUrl:url}]});
function boot(handler = path => path.endsWith('/catalog') ? catalog : result()) {
  const nodes = new Map(), calls = [];
  const node = () => ({children:[],listeners:{},textContent:'',value:'',disabled:false,
    append(...items){this.children.push(...items);}, replaceChildren(...items){this.children=[...items];this.textContent='';},
    addEventListener(type,fn){this.listeners[type]=fn;}});
  new Script(source).runInNewContext({URL,encodeURIComponent,document:{getElementById(id){if(!nodes.has(id))nodes.set(id,node());return nodes.get(id);},createElement:node},
    fetch:async(path,options)=>{calls.push({path,options});const data=await handler(path,options);return data?.ok===false?data:{ok:true,json:async()=>data};}});
  return {nodes,calls,submit(query='List.of'){nodes.get('evidence-query').value=query;return nodes.get('evidence-form').listeners.submit({preventDefault(){}});}};
}
function all(node){return [node,...node.children.flatMap(all)];}

test('page loads only the catalog until a deliberate read-only search', async()=>{
  const app=boot();await settle();assert.equal(app.calls.length,1);
  await app.submit('List.of');assert.equal(app.calls.length,2);
  assert.match(app.calls[1].path,/query=List.of/);assert.ok(app.calls.every(c=>c.options===undefined));
  assert.equal(app.nodes.get('evidence-submit').disabled,false);
});
test('quotation and titles stay text, with safe links and explicit scope', async()=>{
  const app=boot();await settle();await app.submit();
  const nodes=all(app.nodes.get('evidence-results'));
  assert.ok(nodes.some(n=>n.textContent==='<script>not executed</script>'&&n.lang==='en'));
  assert.ok(nodes.some(n=>n.textContent.includes('<img')));
  const link=nodes.find(n=>n.href);assert.equal(link.href,metadata.sourceUrl);assert.equal(link.rel,'noopener noreferrer');
  assert.equal(source.includes('innerHTML'),false);assert.match(html,/전체 원문 검색·의미 검색은 아직 아닙니다/);
  assert.match(html,/변경 감지/);assert.match(html,/학습 기록으로 저장하거나 AI에 전송하지 않습니다/);
});
test('non-official or executable source URLs never become links', async()=>{
  for(const url of ['javascript:alert(1)','https://docs.oracle.com.evil.test/a','http://www.postgresql.org/docs/17/a','https://github.com/attacker/repo','https://user@www.postgresql.org/docs/17/a']){
    const app=boot(path=>path.endsWith('/catalog')?catalog:result('List.of',url));await settle();await app.submit();
    assert.equal(all(app.nodes.get('evidence-results')).filter(n=>n.href).length,0);
  }
});
test('empty results and request failure are not confused, and stale evidence clears', async()=>{
  let mode='found';const app=boot(path=>path.endsWith('/catalog')?catalog:mode==='fail'?{ok:false,status:503}:mode==='empty'?{...result(),items:[],totalMatches:0}:result());
  await settle();await app.submit();mode='empty';await app.submit('우주선');
  assert.ok(all(app.nodes.get('evidence-results')).some(n=>n.textContent.includes('찾지 못했습니다')));
  mode='fail';await app.submit();assert.equal(app.nodes.get('evidence-results').children.length,0);
  assert.match(app.nodes.get('evidence-status').textContent,/503/);assert.match(app.nodes.get('evidence-status').textContent,/0건을 뜻하지 않습니다/);
});
test('a slower old response cannot overwrite the latest search', async()=>{
  const releases=[];const app=boot(path=>path.endsWith('/catalog')?catalog:new Promise(resolve=>releases.push(resolve)));
  await settle();const old=app.submit('old');const recent=app.submit('new');releases[1](result('new'));await recent;
  releases[0](result('old'));await old;assert.match(app.nodes.get('evidence-status').textContent,/‘new’/);
});
test('editing query or source invalidates an in-flight result', async()=>{
  let release;const app=boot(path=>path.endsWith('/catalog')?catalog:new Promise(resolve=>{release=resolve;}));await settle();
  const pending=app.submit();app.nodes.get('evidence-query').listeners.input();release(result());await pending;
  assert.equal(app.nodes.get('evidence-results').children.length,0);assert.equal(app.nodes.get('evidence-status').textContent,'');
  app.nodes.get('evidence-source').value='JAVA21-LIST';const filtered=app.submit();
  assert.match(app.calls.at(-1).path,/sourceId=JAVA21-LIST/);release(result());await filtered;
  app.nodes.get('evidence-source').listeners.change();assert.equal(app.nodes.get('evidence-results').children.length,0);
});
test('catalog failure keeps search disabled until retry succeeds', async()=>{
  let fail=true;const app=boot(()=>fail?{ok:false,status:503}:catalog);await settle();
  assert.equal(app.nodes.get('evidence-submit').disabled,true);await app.submit();assert.equal(app.calls.length,1);
  fail=false;await app.nodes.get('catalog-retry').listeners.click();assert.equal(app.nodes.get('evidence-submit').disabled,false);
});

const explanation = (query='List.of') => ({query,corpusVersion:'test-1',status:'EXPLAINED',answerGenerated:true,
  citationCheck:'RETRIEVED_IDS_ONLY',factVerified:false,model:'qwen3:4b',limitation:'인용 ID만 검사, 사실성 미검증',
  statements:[{text:'<img onerror=evil()> 로컬 설명',excerptIds:['JAVA21-LIST-P1']}]});
function consent(app,checked=true){app.nodes.get('explanation-consent').checked=checked;app.nodes.get('explanation-consent').listeners.change();}
function explain(app){return app.nodes.get('explanation-submit').listeners.click();}
function explainBoot(handler){return boot((path,options)=>path.endsWith('/catalog')?catalog:path.includes('/search?')?result():handler(path,options));}

test('local generation requires a completed search, unchecked consent and a separate click', async()=>{
  const app=explainBoot(()=>explanation());await settle();await explain(app);assert.equal(app.calls.length,1);
  await app.submit();assert.equal(app.nodes.get('explanation-panel').hidden,false);
  assert.equal(app.nodes.get('explanation-consent').checked,false);await explain(app);assert.equal(app.calls.length,2);
  consent(app);assert.equal(app.nodes.get('explanation-submit').disabled,false);assert.equal(app.calls.length,2);
  await explain(app);const call=app.calls.at(-1);assert.equal(call.path,'/api/v3/evidence/explain');assert.equal(call.options.method,'POST');
  assert.deepEqual(JSON.parse(call.options.body),{query:'List.of',sourceId:null,corpusVersion:'test-1',localConsent:true});
  assert.equal(Object.hasOwn(JSON.parse(call.options.body),'evidence'),false);
  const nodes=all(app.nodes.get('explanation-results'));
  assert.ok(nodes.some(n=>n.textContent.includes('<img')));
  assert.equal(nodes.find(n=>n.href)?.href,'#quote-JAVA21-LIST-P1');
  assert.match(app.nodes.get('explanation-status').textContent,/사실 검증 아님/);
  assert.match(html,/이미 시작한 로컬 추론 자체는 동의 해제로 중단되지 않을 수/);
});
test('same-page repeat clicks do not duplicate an active local generation', async()=>{
  let release;const app=explainBoot(()=>new Promise(resolve=>{release=resolve;}));await settle();await app.submit();consent(app);
  const first=explain(app);await explain(app);assert.equal(app.calls.length,3);
  assert.equal(app.nodes.get('explanation-submit').disabled,true);release(explanation());await first;
  assert.equal(app.nodes.get('explanation-submit').disabled,false);
});
test('changing input clears consent and suppresses a delayed explanation', async()=>{
  let release;const app=explainBoot(()=>new Promise(resolve=>{release=resolve;}));await settle();await app.submit();consent(app);
  const pending=explain(app);app.nodes.get('evidence-query').listeners.input();release(explanation());await pending;
  assert.equal(app.nodes.get('explanation-results').children.length,0);assert.equal(app.nodes.get('explanation-panel').hidden,true);
  assert.equal(app.nodes.get('explanation-consent').checked,false);assert.equal(app.nodes.get('explanation-submit').disabled,true);
});
test('revoking consent hides an in-flight response without another call', async()=>{
  let release;const app=explainBoot(()=>new Promise(resolve=>{release=resolve;}));await settle();await app.submit();consent(app);
  const pending=explain(app);consent(app,false);release(explanation());await pending;
  assert.equal(app.nodes.get('explanation-results').children.length,0);assert.equal(app.calls.length,3);
  assert.equal(app.nodes.get('explanation-submit').disabled,true);
});
test('new searches and source changes clear a previous explanation and require new consent', async()=>{
  const app=explainBoot(()=>explanation());await settle();await app.submit();consent(app);await explain(app);
  await app.submit();assert.equal(app.nodes.get('explanation-results').children.length,0);
  assert.equal(app.nodes.get('explanation-consent').checked,false);assert.equal(app.nodes.get('explanation-submit').disabled,true);
  consent(app);app.nodes.get('evidence-source').listeners.change();assert.equal(app.nodes.get('explanation-panel').hidden,true);
});
test('bad citations, unknown status and wrong corpus never leave a partial explanation', async()=>{
  for(const data of [{...explanation(),factVerified:true},{...explanation(),corpusVersion:'old'},
    {...explanation(),statements:[{text:'unsupported',excerptIds:['INVENTED']}]},
    {...explanation(),status:'TRUSTED'}, {...explanation(),statements:[]},
    {...explanation(),citationCheck:'FACT_VERIFIED'}]){
    const app=explainBoot(()=>data);await settle();await app.submit();consent(app);await explain(app);
    assert.equal(app.nodes.get('explanation-results').children.length,0);assert.match(app.nodes.get('explanation-status').textContent,/표시하지 않습니다/);
  }
});
test('model refusal and local failure stay distinct, with no automatic retry or paid fallback', async()=>{
  for(const code of [409,429,502,503]){
    let fail=false;const app=explainBoot(()=>fail?{ok:false,status:code}:explanation());await settle();await app.submit();consent(app);await explain(app);
    fail=true;await explain(app);assert.equal(app.nodes.get('explanation-results').children.length,0);
    assert.match(app.nodes.get('explanation-status').textContent,new RegExp(String(code)));assert.equal(app.calls.length,4);
  }
  const app=explainBoot(()=>({...explanation(),status:'INSUFFICIENT_EVIDENCE',statements:[],answerGenerated:false,citationCheck:'NOT_APPLICABLE'}));
  await settle();await app.submit();consent(app);await explain(app);assert.match(app.nodes.get('explanation-status').textContent,/부족하다고 응답/);
  assert.equal(all(app.nodes.get('explanation-results')).filter(n=>n.href).length,0);
});
test('scope restriction shows original evidence but cannot be bypassed by checking consent', async()=>{
  const app=boot(path=>path.endsWith('/catalog')?catalog:{...result(),explanationAllowed:false,scopeNotice:'H2 설명 제한 <img onerror=evil()>'});
  await settle();await app.submit();
  assert.equal(app.nodes.get('explanation-panel').hidden,true);
  assert.ok(all(app.nodes.get('evidence-results')).some(n=>n.textContent==='H2 설명 제한 <img onerror=evil()>'));
  consent(app);await explain(app);assert.equal(app.calls.length,2);
  assert.equal(app.nodes.get('explanation-submit').disabled,true);
});
test('missing or malformed scope contract fails closed without local generation', async()=>{
  for(const fields of [{explanationAllowed:undefined},{explanationAllowed:'true'},{scopeNotice:undefined},{scopeNotice:{}}]){
    const app=boot(path=>path.endsWith('/catalog')?catalog:{...result(),...fields});
    await settle();await app.submit();consent(app);await explain(app);
    assert.equal(app.nodes.get('explanation-panel').hidden,true);
    assert.equal(app.nodes.get('evidence-results').children.length,0);
    assert.equal(app.calls.length,2);
  }
});
