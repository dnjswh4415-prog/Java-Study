const test=require('node:test');
const assert=require('node:assert/strict');
const {readFileSync}=require('node:fs');
const {Script}=require('node:vm');
const source=readFileSync('src/main/resources/static/study-hub.js','utf8');
const html=readFileSync('src/main/resources/static/study-hub.html','utf8');
const settle=()=>new Promise(resolve=>setImmediate(resolve));
const fixtures={
 '/api/progress':{total:8,correct:3,due:2},
 '/api/study-plan?limit=5':{items:[{questionId:106,category:'REVIEW',topicTitle:'Java',prompt:'<img onerror=evil()>',why:'기한 복습'}]},
 '/api/v1/activity?limit=5':{attempts:[{questionId:106,topicTitle:'Java',prompt:'객관식',createdAt:'today',correct:false}]},
 '/api/recall/questions':[{id:1001,category:'REVIEW',topicTitle:'Java',title:'인출 <script>',variantCount:2,nextReviewAt:'tomorrow'}],
 '/api/recall/sessions?limit=5':[{id:43,title:'인출 기록',createdAt:'today',status:'ASSESSED',selfRating:'GOOD'}]
};
function boot(handler=path=>fixtures[path]) {
 const nodes=new Map(),calls=[];
 const node=()=>({children:[],listeners:{},textContent:'',disabled:false,
  append(...items){this.children.push(...items);},replaceChildren(...items){this.children=[...items];},addEventListener(type,fn){this.listeners[type]=fn;}});
 new Script(source).runInNewContext({document:{getElementById(id){if(!nodes.has(id))nodes.set(id,node());return nodes.get(id);},createElement:node},
  encodeURIComponent,Date,
  fetch:async(path,options)=>{calls.push({path,options});const result=await handler(path);return result?.ok===false?result:{ok:true,json:async()=>result};}
 });
 return {nodes,calls};
}

test('hub uses separate read-only modes with links to exact recall history',async()=>{
 const app=boot();await settle();
 assert.equal(app.calls.length,5);assert.ok(app.calls.every(c=>c.options===undefined));
 assert.match(app.nodes.get('objective-summary').textContent,/풀이 8회 · 정답 3회/);
 assert.match(app.nodes.get('recall-summary').textContent,/1개 개념 · 2문항/);
 assert.match(app.nodes.get('recall-summary').textContent,/정답 수 아님/);
 assert.equal(app.nodes.get('recall-history').children[0].children[0].href,'/recall.html?id=43');
 assert.equal(app.nodes.get('recall-plan').children[0].children[0].href,'/recall.html?questionId=1001');
 assert.equal(app.nodes.get('objective-plan').children[0].children[0].href,'/index.html?practice=106');
 assert.equal(app.nodes.get('objective-history').children[0].children[0].href,'/index.html?practice=106');
});

test('untrusted titles and prompts remain text and limitations are explicit',async()=>{
 const app=boot();await settle();
 assert.match(app.nodes.get('objective-plan').children[0].children[0].textContent,/<img/);
 assert.match(app.nodes.get('recall-plan').children[0].children[0].textContent,/<script>/);
 assert.equal(source.includes('innerHTML'),false);
 assert.match(html,/정오답과 자기평가를 합산하지 않습니다/);
 assert.match(html,/각 모드 안에서만/);
 assert.match(html,/원자적 통계 시점은 아닙니다/);
});

test('a failed objective request clears stale objective figures without hiding recall',async()=>{
 let fail=false;
 const app=boot(path=>fail&&path==='/api/progress'?{ok:false,status:503}:fixtures[path]);
 await settle();fail=true;
 await app.nodes.get('refresh').listeners.click();
 assert.match(app.nodes.get('objective-error').textContent,/503/);
 assert.match(app.nodes.get('objective-summary').textContent,/0건으로 해석하지 마세요/);
 assert.equal(app.nodes.get('objective-plan').children.length,0);
 assert.equal(app.nodes.get('objective-history').children.length,0);
 assert.equal(app.nodes.get('objective-updated').textContent,'');
 assert.match(app.nodes.get('recall-summary').textContent,/2문항/);
 assert.equal(app.nodes.get('refresh').disabled,false);
});

test('empty plans and histories show absence rather than fabricated activity',async()=>{
 const app=boot(path=>path==='/api/progress'?{total:0,correct:0,due:0}:path.includes('study-plan')?{items:[]}:path.includes('/v1/activity')?{attempts:[]}:[]);
 await settle();
 assert.match(app.nodes.get('objective-history').children[0].textContent,/아직 객관식/);
 assert.match(app.nodes.get('recall-history').children[0].textContent,/아직 인출/);
 assert.match(app.nodes.get('recall-summary').textContent,/0개 개념 · 0문항/);
});

test('all twelve two-prompt groups show twenty-four without changing objective totals',async()=>{
 const groups=Array.from({length:12},(_,i)=>({id:1001+i,category:'NEW',topicTitle:'개념',title:`그룹 ${i+1}`,variantCount:2}));
 const app=boot(path=>path==='/api/recall/questions'?groups:fixtures[path]);
 await settle();
 assert.match(app.nodes.get('recall-summary').textContent,/12개 개념 · 24문항/);
 assert.match(app.nodes.get('objective-summary').textContent,/풀이 8회 · 정답 3회/);
 assert.equal(app.nodes.get('recall-plan').children.length,12);
 assert.ok(app.calls.every(c=>c.options===undefined));
 assert.match(html,/12개 개념·24문항/);
 assert.match(readFileSync('src/main/resources/static/recall.html','utf8'),/인출 24문항/);
});

test('overlapping refreshes do not issue another batch of requests',async()=>{
 const releases=[];
 const app=boot(path=>new Promise(resolve=>releases.push(()=>resolve(fixtures[path]))));
 assert.equal(app.calls.length,5);
 await app.nodes.get('refresh').listeners.click();assert.equal(app.calls.length,5);
 for(const release of releases)release();
 await settle();assert.equal(app.nodes.get('refresh').disabled,false);
});
