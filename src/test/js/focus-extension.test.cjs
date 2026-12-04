const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const {parseDomains} = require('../../../focus-extension/domain.js');

const source = fs.readFileSync(path.join(__dirname, '../../../focus-extension/background.js'), 'utf8');
const manifest = require('../../../focus-extension/manifest.json');

function harness(config, session, offline = false) {
  const calls = [];
  let fetched = 0;
  const event = {addListener() {}};
  const chrome = {
    storage: {local: {
      async get() {return config;},
      async set(value) {calls.push({record:value});}
    }, onChanged:event},
    declarativeNetRequest: {async updateSessionRules(value) {calls.push({rules:value});}},
    runtime:{onInstalled:event,onStartup:event,onMessage:event},
    alarms:{onAlarm:event,create() {}}
  };
  const context = {
    chrome, AbortController, setTimeout, clearTimeout, Date,
    importScripts() {context.parseDomains = parseDomains;},
    async fetch(url, options) {
      fetched++;
      assert.equal(url, 'http://127.0.0.1:8080/api/focus/current');
      assert.equal(options.credentials, 'omit');
      if (offline) throw new Error('server offline');
      return {ok:true,async json(){return {session};}};
    }
  };
  vm.createContext(context);
  vm.runInContext(source,context);
  return {sync:context.sync,calls,get fetched(){return fetched;}};
}

test('rejects URL/wildcard/local addresses and accepts ASCII domains only', () => {
  assert.deepEqual(parseDomains('YouTube.com\nwww.youtube.com, youtube.com'),['youtube.com','www.youtube.com']);
  for (const input of ['https://youtube.com','*.example.org','127.0.0.1','localhost',
    'sub.local','bad.example','evil.com:8080','ev il.com','한국어.kr']) {
    assert.throws(() => parseDomains(input),input);
  }
  assert.throws(() => parseDomains(Array.from({length:21},(_,i)=>`site${i}.com`).join('\n')));
});

test('manifest uses MV3, loopback only and no tabs/history permissions', () => {
  assert.equal(manifest.manifest_version,3);
  assert.deepEqual(manifest.host_permissions,['http://127.0.0.1:8080/*']);
  assert.ok(!manifest.permissions.includes('tabs'));
  assert.ok(!manifest.permissions.includes('history'));
});

test('only active FOCUS installs main-frame session rules for chosen domains', async () => {
  const environment = harness({enabled:true,domains:['youtube.com','reddit.com']},{state:'FOCUS'});
  const result = await environment.sync();
  const update = environment.calls.find(call => call.rules).rules;
  assert.equal(result.blockedCount,2);
  assert.deepEqual(Array.from(update.addRules, rule => rule.condition.requestDomains[0]),['youtube.com','reddit.com']);
  assert.ok(update.addRules.every(rule => rule.action.type === 'block' && rule.condition.resourceTypes[0] === 'main_frame'));
  assert.equal(update.removeRuleIds.length,20);
});

test('pause, break, offline and explicit off remove all blocking rules', async () => {
  for (const [config, session, offline, expectedFetch] of [
    [{enabled:true,domains:['reddit.com']},{state:'PAUSED'},false,1],
    [{enabled:true,domains:['reddit.com']},{state:'BREAK'},false,1],
    [{enabled:true,domains:['reddit.com']},null,true,1],
    [{enabled:false,domains:['reddit.com']},null,false,0]
  ]) {
    const environment = harness(config,session,offline);
    const result = await environment.sync();
    assert.equal(result.blockedCount,0);
    assert.equal(environment.calls.find(call => call.rules).rules.addRules.length,0);
    assert.equal(environment.fetched,expectedFetch);
  }
});
