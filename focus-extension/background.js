/* Chrome MV3 service worker. No browsing history, tab URL or page content is collected. */
importScripts('domain.js');

const RULE_IDS = Array.from({length:20}, (_,i) => 1001+i);
const CURRENT_URL = 'http://127.0.0.1:8080/api/focus/current';
let queued = Promise.resolve();

async function sync() {
  let desired = [];
  let status = '차단 꺼짐';
  try {
    const settings = await chrome.storage.local.get(['enabled','domains']);
    const domains = parseDomains((settings.domains || []).join('\n'));
    if (settings.enabled && domains.length) {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 3000);
      try {
        const response = await fetch(CURRENT_URL, {cache:'no-store',credentials:'omit',signal:controller.signal});
        if (!response.ok) throw new Error('로컬 서버 응답 오류');
        const data = await response.json();
        if (data.session?.state === 'FOCUS') {
          desired = domains.map((domain, index) => ({
            id:RULE_IDS[index], priority:1, action:{type:'block'},
            condition:{requestDomains:[domain],resourceTypes:['main_frame']}
          }));
          status = `집중 중 · ${desired.length}개 사이트 차단`;
        } else {
          status = data.session?.state === 'BREAK' ? '휴식 중 · 차단 해제' : '집중 외 시간 · 차단 해제';
        }
      } finally { clearTimeout(timer); }
    } else if (settings.enabled) {
      status = '차단할 도메인을 먼저 입력하세요.';
    }
  } catch (_) {
    // The API or configuration is unavailable: fail open to avoid trapping the user.
    desired = [];
    status = '서버 또는 설정 오류 · 차단 해제';
  }
  try {
    await chrome.declarativeNetRequest.updateSessionRules({removeRuleIds:RULE_IDS,addRules:desired});
  } catch (_) {
    // A Chrome rule error cannot be overridden; attempt one more explicit removal.
    desired = [];
    status = '브라우저 규칙 오류 · 확장 설정을 확인하세요.';
    try { await chrome.declarativeNetRequest.updateSessionRules({removeRuleIds:RULE_IDS}); } catch (_) { /* see status */ }
  }
  try {
    await chrome.storage.local.set({lastSync:{at:Date.now(),status,blockedCount:desired.length}});
  } catch (_) { /* Rule cleanup above does not depend on recording UI state. */ }
  return {status,blockedCount:desired.length};
}

function queueSync() {
  queued = queued.catch(() => {}).then(sync);
  return queued;
}
function boot() {
  chrome.alarms.create('focus-sync', {periodInMinutes:1});
  queueSync();
}
chrome.runtime.onInstalled.addListener(boot);
chrome.runtime.onStartup.addListener(boot);
chrome.alarms.onAlarm.addListener(alarm => { if (alarm.name === 'focus-sync') queueSync(); });
chrome.storage.onChanged.addListener((changes,area) => {
  if (area === 'local' && (changes.enabled || changes.domains)) queueSync();
});
chrome.runtime.onMessage.addListener((message,sender,respond) => {
  if (message?.type !== 'SYNC') return;
  queueSync().then(respond, () => respond({status:'동기화 실패',blockedCount:0}));
  return true;
});
