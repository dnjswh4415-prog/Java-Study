'use strict';
const el = id => document.getElementById(id);
let requestSequence = 0, catalogReady = false, catalogLoading = false;
let lastSearch = null, explanationSequence = 0, explanationBusy = false;
function text(parent, tag, value) {
  const node = document.createElement(tag); node.textContent = value; parent.append(node); return node;
}
function safeOfficialUrl(value) {
  try {
    const url = new URL(value);
    if (url.protocol !== 'https:' || url.username || url.password || url.port) return null;
    const allowed = (url.hostname === 'docs.oracle.com' && url.pathname.startsWith('/en/java/javase/21/docs/api/')) ||
      (url.hostname === 'www.postgresql.org' && url.pathname.startsWith('/docs/17/')) ||
      (url.hostname === 'github.com' && url.pathname.startsWith('/spring-projects/spring-framework/blob/e354390837e62c77a7ac386960df33fb357724b8/framework-docs/'));
    return allowed ? url.href : null;
  } catch { return null; }
}
function sourceLink(parent, value) {
  const href = safeOfficialUrl(value);
  if (!href) { text(parent, 'p', '공식 출처 주소를 확인할 수 없어 링크를 표시하지 않습니다.'); return; }
  const a = text(parent, 'a', '공식 출처에서 문맥 확인 →');
  a.href = href; a.target = '_blank'; a.rel = 'noopener noreferrer';
}
async function api(path, options) {
  const response = await fetch(path, options);
  if (!response.ok) throw new Error(`조회 실패 (${response.status})`);
  return response.json();
}
function updateExplanationButton() {
  el('explanation-submit').disabled = !lastSearch || !el('explanation-consent').checked || explanationBusy;
}
function clearExplanation() {
  explanationSequence++; el('explanation-results').replaceChildren(); el('explanation-status').textContent = '';
  el('explanation-consent').checked = false; updateExplanationButton();
}
function forgetSearch() {
  lastSearch = null; clearExplanation(); el('explanation-panel').hidden = true;
}
function invalidate() {
  forgetSearch(); requestSequence++; el('evidence-results').replaceChildren(); el('evidence-status').textContent = '';
  el('evidence-submit').disabled = !catalogReady;
}
async function loadCatalog() {
  if (catalogLoading) return;
  catalogLoading = true; catalogReady = false; invalidate();
  el('catalog-retry').disabled = true; el('evidence-source').disabled = true;
  el('evidence-catalog').replaceChildren();
  try {
    const data = await api('/api/v3/evidence/catalog');
    text(el('evidence-catalog'), 'p', `${data.corpusVersion} · ${data.sources.length}건 · ${data.excerptCount}개 발췌`);
    text(el('evidence-catalog'), 'p', data.limitation);
    el('evidence-source').replaceChildren();
    const all = text(el('evidence-source'), 'option', '전체 수록 자료'); all.value = '';
    for (const source of data.sources) {
      const option = text(el('evidence-source'), 'option', `${source.documentVersion} · ${source.title}`); option.value = source.sourceId;
      const item = text(el('evidence-catalog'), 'article', '');
      text(item, 'h3', `${source.sourceId} · ${source.title}`);
      text(item, 'p', `${source.documentVersion} · 확인일 ${source.retrievedOn} · 발췌 ${source.excerptCount}개`);
      text(item, 'p', source.versionNote); text(item, 'p', source.attribution); sourceLink(item, source.sourceUrl);
    }
    catalogReady = true;
  } catch (error) {
    el('evidence-catalog').replaceChildren();
    text(el('evidence-catalog'), 'p', `${error.message || '연결 오류'} · 0건으로 해석하지 마세요. 목록을 다시 조회하세요.`);
  } finally {
    catalogLoading = false; el('catalog-retry').disabled = false;
    el('evidence-submit').disabled = !catalogReady; el('evidence-source').disabled = !catalogReady;
  }
}
function renderResult(data) {
  if (!Array.isArray(data.items) || data.answerGenerated !== false || typeof data.explanationAllowed !== 'boolean' || typeof data.scopeNotice !== 'string') throw new Error('발췌 검색 응답을 확인할 수 없습니다.');
  el('evidence-results').replaceChildren();
  el('evidence-status').textContent = `‘${data.query}’ · 일치 ${data.totalMatches}개 중 ${data.items.length}개 표시 · ${data.corpusVersion}`;
  text(el('evidence-results'), 'p', data.limitation);
  if (data.scopeNotice) text(el('evidence-results'), 'p', data.scopeNotice);
  if (!data.items.length) text(el('evidence-results'), 'p', '수록한 키워드에서 찾지 못했습니다. 범위 밖 주제를 추측해 답하지 않습니다.');
  for (const item of data.items) {
    const article = text(el('evidence-results'), 'article', ''); article.id = 'quote-' + item.excerptId;
    text(article, 'h3', `${item.excerptId} · ${item.title}`);
    text(article, 'p', `${item.documentVersion} · 확인일 ${item.retrievedOn}`);
    text(article, 'p', `${item.section} — ${item.locator}`);
    const quote = text(article, 'blockquote', item.quote); quote.lang = 'en';
    text(article, 'p', `일치한 내부 편집 키워드: ${item.matchedKeywords.join(', ')} (정답 확률 아님)`);
    text(article, 'p', item.versionNote); text(article, 'p', item.attribution);
    const details = text(article, 'details', ''); text(details, 'summary', '저장 발췌 SHA-256 확인');
    text(details, 'code', item.textSha256); sourceLink(article, item.sourceUrl);
  }
  lastSearch = data.explanationAllowed && data.items.length ?
    {query: data.query, corpusVersion: data.corpusVersion, sourceId: el('evidence-source').value || null, items: data.items} : null;
  clearExplanation(); el('explanation-panel').hidden = !lastSearch;
}
function renderExplanation(data, selected) {
  const allowed = new Set(selected.items.map(item => item.excerptId));
  const explained = data.status === 'EXPLAINED';
  if (data.query !== selected.query || data.corpusVersion !== selected.corpusVersion || data.factVerified !== false ||
      !Array.isArray(data.statements) || data.statements.length > 4 ||
      (explained ? data.answerGenerated !== true || data.citationCheck !== 'RETRIEVED_IDS_ONLY' || !data.statements.length :
        data.status !== 'INSUFFICIENT_EVIDENCE' || data.answerGenerated !== false || data.statements.length !== 0) ||
      data.statements.some(row => typeof row.text !== 'string' || !row.text.trim() || row.text.length > 700 ||
        !Array.isArray(row.excerptIds) || !row.excerptIds.length || row.excerptIds.length > 3 ||
        new Set(row.excerptIds).size !== row.excerptIds.length || row.excerptIds.some(id => !allowed.has(id))))
    throw new Error('설명 형식 또는 인용 ID를 확인할 수 없습니다.');
  el('explanation-results').replaceChildren();
  el('explanation-status').textContent = explained ? '로컬 설명 수신 · 인용 ID 포함 여부만 검사 (사실 검증 아님)' : '모델이 발췌 근거가 부족하다고 응답했습니다. 질문의 답이 없다는 증명은 아닙니다.';
  text(el('explanation-results'), 'p', `로컬 모델: ${data.model} · ${data.corpusVersion}`);
  text(el('explanation-results'), 'p', data.limitation);
  for (const row of data.statements) {
    const article = text(el('explanation-results'), 'article', ''); text(article, 'p', row.text);
    for (const id of row.excerptIds) {
      const link = text(article, 'a', `${id} 원문과 직접 비교 → `); link.href = '#quote-' + encodeURIComponent(id);
    }
  }
}
async function explain() {
  if (!lastSearch || explanationBusy || !el('explanation-consent').checked) return;
  const selected = lastSearch, sequence = ++explanationSequence;
  explanationBusy = true; updateExplanationButton();
  el('explanation-results').replaceChildren(); el('explanation-status').textContent = '같은 PC의 Ollama에 설명을 요청하는 중… (최대 약 120초)';
  try {
    const data = await api('/api/v3/evidence/explain', {method: 'POST', headers: {'Content-Type': 'application/json'},
      body: JSON.stringify({query: selected.query, sourceId: selected.sourceId, corpusVersion: selected.corpusVersion, localConsent: true})});
    if (sequence === explanationSequence && selected === lastSearch) renderExplanation(data, selected);
  } catch (error) {
    if (sequence === explanationSequence && selected === lastSearch) {
      el('explanation-results').replaceChildren();
      el('explanation-status').textContent = `${error.message || '연결 오류'} · 설명을 표시하지 않습니다. 원문을 확인하세요. 409이면 재검색, 429이면 기존 요청 완료 후 재시도, 502이면 응답 형식/인용 문제, 503이면 로컬 모델 설정·연결을 확인하세요. 유료 API로 자동 전환하지 않습니다.`;
    }
  } finally { explanationBusy = false; updateExplanationButton(); }
}
async function search(event) {
  event.preventDefault(); if (!catalogReady) return;
  forgetSearch(); const sequence = ++requestSequence;
  el('evidence-results').replaceChildren(); el('evidence-status').textContent = '발췌를 찾는 중…'; el('evidence-submit').disabled = true;
  const query = el('evidence-query').value.trim(), source = el('evidence-source').value;
  try {
    if (!query || query.length > 160) throw new Error('검색어는 1~160자로 입력하세요.');
    const data = await api('/api/v3/evidence/search?query=' + encodeURIComponent(query) + (source ? '&sourceId=' + encodeURIComponent(source) : ''));
    if (sequence === requestSequence) renderResult(data);
  } catch (error) {
    if (sequence === requestSequence) {
      el('evidence-results').replaceChildren();
      el('evidence-status').textContent = `${error.message || '연결 오류'} · 검색 실패는 근거 0건을 뜻하지 않습니다. 다시 검색하세요.`;
    }
  } finally { if (sequence === requestSequence) el('evidence-submit').disabled = false; }
}
el('evidence-form').addEventListener('submit', search);
el('evidence-query').addEventListener('input', invalidate);
el('evidence-source').addEventListener('change', invalidate);
el('catalog-retry').addEventListener('click', loadCatalog);
el('explanation-submit').addEventListener('click', explain);
el('explanation-consent').addEventListener('change', () => {
  explanationSequence++; el('explanation-results').replaceChildren(); el('explanation-status').textContent = '';
  updateExplanationButton();
});
loadCatalog();
