'use strict';
const el = id => document.getElementById(id);
let requestSequence = 0, catalogReady = false, catalogLoading = false;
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
async function api(path) {
  const response = await fetch(path);
  if (!response.ok) throw new Error(`조회 실패 (${response.status})`);
  return response.json();
}
function invalidate() {
  requestSequence++; el('evidence-results').replaceChildren(); el('evidence-status').textContent = '';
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
  if (!Array.isArray(data.items) || data.answerGenerated !== false) throw new Error('발췌 검색 응답을 확인할 수 없습니다.');
  el('evidence-results').replaceChildren();
  el('evidence-status').textContent = `‘${data.query}’ · 일치 ${data.totalMatches}개 중 ${data.items.length}개 표시 · ${data.corpusVersion}`;
  text(el('evidence-results'), 'p', data.limitation);
  if (!data.items.length) text(el('evidence-results'), 'p', '수록한 키워드에서 찾지 못했습니다. 범위 밖 주제를 추측해 답하지 않습니다.');
  for (const item of data.items) {
    const article = text(el('evidence-results'), 'article', '');
    text(article, 'h3', `${item.excerptId} · ${item.title}`);
    text(article, 'p', `${item.documentVersion} · 확인일 ${item.retrievedOn}`);
    text(article, 'p', `${item.section} — ${item.locator}`);
    const quote = text(article, 'blockquote', item.quote); quote.lang = 'en';
    text(article, 'p', `일치한 내부 편집 키워드: ${item.matchedKeywords.join(', ')} (정답 확률 아님)`);
    text(article, 'p', item.versionNote); text(article, 'p', item.attribution);
    const details = text(article, 'details', ''); text(details, 'summary', '저장 발췌 SHA-256 확인');
    text(details, 'code', item.textSha256); sourceLink(article, item.sourceUrl);
  }
}
async function search(event) {
  event.preventDefault(); if (!catalogReady) return;
  const sequence = ++requestSequence;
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
loadCatalog();
