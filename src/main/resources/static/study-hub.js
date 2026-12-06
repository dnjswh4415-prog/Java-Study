'use strict';
const el = id => document.getElementById(id);
const categories = {REVIEW:'기한 복습', NEW:'새 개념', EARLY:'조기 연습'};
const states = {OPEN:'답 제출 전', ANSWERED:'자기평가 대기', ASSESSED:'자기평가 저장'};
const ratings = {AGAIN:'못 떠올림', HARD:'부분적으로 떠올림', GOOD:'핵심을 설명함'};
let loading = false;
async function api(path) {
  const response = await fetch(path);
  if (!response.ok) throw new Error(`조회 실패 (${response.status})`);
  return response.json();
}
function linkRow(list, label, href) {
  const li = document.createElement('li');
  const a = document.createElement('a');
  a.textContent = label; a.href = href; li.append(a); el(list).append(li);
}
function empty(list, text) {
  if (el(list).children.length) return;
  const li = document.createElement('li'); li.textContent = text; el(list).append(li);
}
function clear(mode) {
  for (const part of ['plan','history']) el(`${mode}-${part}`).replaceChildren();
  el(`${mode}-error`).textContent = '';
  el(`${mode}-updated`).textContent = '';
}
function failed(mode, error) {
  clear(mode);
  el(`${mode}-summary`).textContent = '이 모드의 정보를 불러오지 못했습니다. 0건으로 해석하지 마세요.';
  el(`${mode}-error`).textContent = `${error.message || '연결 오류'} · 새로고침으로 다시 조회하세요.`;
}
async function objective() {
  try {
    const [progress, plan, activity] = await Promise.all([
      api('/api/progress'), api('/api/study-plan?limit=5'), api('/api/v1/activity?limit=5')
    ]);
    clear('objective');
    el('objective-summary').textContent = `객관식 누적 풀이 ${progress.total}회 · 정답 ${progress.correct}회 · 기한 복습 ${progress.due}개 (인출 제외)`;
    for (const item of plan.items.slice(0,5)) {
      linkRow('objective-plan', `${item.category === 'REVIEW' ? '복습' : '새 문제'} · ${item.topicTitle} · ${item.prompt} — ${item.why}`, `/index.html?practice=${encodeURIComponent(item.questionId)}`);
    }
    for (const item of activity.attempts.slice(0,5)) {
      linkRow('objective-history', `${item.createdAt} · ${item.topicTitle} · ${item.prompt} · ${item.correct ? '정답' : '오답'}`, `/index.html?practice=${encodeURIComponent(item.questionId)}`);
    }
    empty('objective-plan','지금 추천할 새 문제나 기한 복습이 없습니다.');
    empty('objective-history','아직 객관식 풀이 기록이 없습니다.');
    el('objective-updated').textContent = `이 모드 조회 완료: ${new Date().toLocaleString('ko-KR')}`;
  } catch (error) { failed('objective', error); }
}
async function recall() {
  try {
    const [questions, history] = await Promise.all([api('/api/recall/questions'),api('/api/recall/sessions?limit=5')]);
    clear('recall');
    const due = questions.filter(q => q.category === 'REVIEW').length;
    const fresh = questions.filter(q => q.category === 'NEW').length;
    el('recall-summary').textContent = `인출 ${questions.length}개 개념 · ${questions.reduce((sum,q)=>sum+(q.variantCount || 1),0)}문항 · 기한 복습 ${due}개 개념 · 새 개념 ${fresh}개 (정답 수 아님)`;
    for (const item of questions) {
      linkRow('recall-plan', `${categories[item.category] || '상태 확인'} · ${item.topicTitle} · ${item.title} · ${item.variantCount || 1}문항${item.nextReviewAt ? ` · 예정 ${item.nextReviewAt}` : ''}`, `/recall.html?questionId=${encodeURIComponent(item.id)}`);
    }
    for (const item of history.slice(0,5)) {
      linkRow('recall-history', `${item.createdAt} · ${item.title} · ${states[item.status] || '상태 확인'}${item.selfRating ? ` · ${ratings[item.selfRating] || '평가 확인'}` : ''}`, `/recall.html?id=${encodeURIComponent(item.id)}`);
    }
    empty('recall-plan','현재 인출 개념이 없습니다.');
    empty('recall-history','아직 인출 기록이 없습니다.');
    el('recall-updated').textContent = `이 모드 조회 완료: ${new Date().toLocaleString('ko-KR')}`;
  } catch (error) { failed('recall', error); }
}
async function load() {
  if (loading) return;
  loading = true; el('refresh').disabled = true;
  try { await Promise.all([objective(),recall()]); }
  finally { loading = false; el('refresh').disabled = false; }
}
el('refresh').addEventListener('click',load);
load();
