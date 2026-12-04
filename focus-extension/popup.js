const $ = id => document.getElementById(id);
async function showStatus() {
  const {lastSync} = await chrome.storage.local.get('lastSync');
  $('status').textContent = lastSync
    ? `${lastSync.status} · ${new Date(lastSync.at).toLocaleTimeString('ko-KR')}`
    : '아직 동기화하지 않았습니다.';
}
async function manualSync() {
  const result = await chrome.runtime.sendMessage({type:'SYNC'});
  if (!result) throw new Error('확장 프로그램이 응답하지 않습니다. 다시 로드해 주세요.');
  await showStatus();
}
$('settings').addEventListener('submit', async event => {
  event.preventDefault(); $('error').textContent='';
  try {
    const domains = parseDomains($('domains').value);
    const enabled = $('enabled').checked;
    if (enabled && !domains.length) throw new Error('차단을 켜려면 사이트를 입력해 주세요.');
    await chrome.storage.local.set({enabled,domains});
    await manualSync();
  } catch(e) { $('error').textContent=e.message; }
});
$('sync').addEventListener('click', async () => {
  $('error').textContent='';
  try { await manualSync(); } catch(e) { $('error').textContent=e.message; }
});
chrome.storage.onChanged.addListener((changes,area) => {
  if (area === 'local' && changes.lastSync) showStatus().catch(() => {});
});
(async () => {
  try {
    const settings = await chrome.storage.local.get(['enabled','domains']);
    $('enabled').checked = !!settings.enabled;
    $('domains').value = (settings.domains || []).join('\n');
    await manualSync();
  } catch(e) { $('error').textContent=e.message; }
})();
