'use strict';
const el = id => document.getElementById(id);
const labels = {AGAIN: '못 떠올림', HARD: '부분적으로 떠올림', GOOD: '핵심을 설명함'};
const statuses = {OPEN: '답 제출 전', ANSWERED: '자기평가 대기', ASSESSED: '자기평가 저장'};
let currentId = null;
let busy = false;
const selectedQuestion = new URLSearchParams(window.location.search).get('questionId');
async function api(path, options) {
  const response = await fetch(path, options);
  if (!response.ok) throw new Error(`요청 실패 (${response.status}). 저장 요청이었다면 이 기록을 다시 불러와 상태를 확인하세요.`);
  return response.json();
}
function post(path, data) { return api(path, {method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(data)}); }
function safeId(value) { return /^[1-9]\d*$/.test(String(value)) && Number.isSafeInteger(Number(value)); }
async function action(work) {
  if (busy) return;
  busy = true;
  el('message').textContent = '';
  document.querySelectorAll('button').forEach(button => { button.disabled = true; });
  try { await work(); } catch (error) { el('message').textContent = error.message || '연결 오류입니다. 기록을 다시 불러와 저장 상태를 확인하세요.'; }
  finally {
    busy = false;
    document.querySelectorAll('button').forEach(button => { button.disabled = false; });
    el('submit').disabled = el('answer').disabled;
  }
}
function render(session) {
  currentId = session.id;
  window.history.replaceState(null, '', `/recall.html?id=${encodeURIComponent(session.id)}`);
  el('session').hidden = false;
  el('session-title').textContent = `${session.topicTitle} · ${session.title} · ${statuses[session.status]}`;
  el('prompt').textContent = session.prompt;
  const difficulty = {FOUNDATION: '기초', APPLICATION: '적용'}[session.difficulty] || '분류 기록 없음';
  const exposure = session.previousExposures == null ? '기록 없음' : `${session.previousExposures}회`;
  el('version').textContent = `${session.version} · 편집 분류: ${difficulty} · 시작 전 같은 문항 노출: ${exposure}`;
  el('answer').value = session.answer || '';
  el('answer').disabled = session.status !== 'OPEN';
  el('submit').disabled = session.status !== 'OPEN';
  el('feedback').hidden = !session.feedback;
  // Clear stale feedback when moving back to an unanswered session.
  el('reference').textContent = session.feedback?.referenceAnswer || '';
  el('rubric').textContent = session.feedback?.rubric || '';
  el('practice').removeAttribute('href');
  if (session.feedback) el('practice').href = `/?practice=${encodeURIComponent(session.feedback.practiceQuestionId)}`;
  el('assessment').hidden = session.status !== 'ANSWERED';
  el('outcome').textContent = session.status === 'ASSESSED'
    ? `자기평가: ${labels[session.selfRating]} · 다음 복습: ${session.nextReviewAt} · ${session.scheduleChanged ? '일정 저장' : '조기 연습으로 기존 일정·연속 횟수 유지'}` : '';
  el('limitation').textContent = session.limitation;
}
async function lists() {
  const [questions, history] = await Promise.all([api('/api/recall/questions'), api('/api/recall/sessions?limit=20')]);
  el('questions').replaceChildren();
  const visible = selectedQuestion === null ? questions : questions.filter(q => String(q.id) === selectedQuestion);
  if (selectedQuestion !== null && visible.length === 0) el('message').textContent = '선택한 인출 개념을 찾을 수 없습니다. 전체 목록으로 돌아가세요.';
  for (const question of visible) {
    const li = document.createElement('li');
    const button = document.createElement('button');
    button.type = 'button';
    const category = {REVIEW: '기한 복습', NEW: '새 문제', EARLY: '조기 연습'}[question.category];
    button.textContent = `${category} · ${question.topicTitle} · ${question.title} · ${question.variantCount || 1}문항 중 시작/재개`;
    button.addEventListener('click', () => action(async () => {
      render(await post('/api/recall/sessions', {questionId: question.id}));
      await lists();
    }));
    li.append(button);
    if (question.nextReviewAt) { const small = document.createElement('small'); small.textContent = ` 예정: ${question.nextReviewAt}`; li.append(small); }
    el('questions').append(li);
  }
  el('history').replaceChildren();
  for (const record of history) {
    const li = document.createElement('li');
    const link = document.createElement('a');
    link.href = `/recall.html?id=${encodeURIComponent(record.id)}`;
    link.textContent = `${record.createdAt} · ${record.title} · ${statuses[record.status]}${record.selfRating ? ` · ${labels[record.selfRating]}` : ''}`;
    li.append(link); el('history').append(li);
  }
}
el('answer-form').addEventListener('submit', event => {
  event.preventDefault();
  if (!currentId || el('answer').disabled) return;
  const answer = el('answer').value;
  if (!answer.trim() || answer.length > 3000) { el('message').textContent = '공백이 아닌 1~3000자의 답변을 적어주세요.'; return; }
  return action(async () => { render(await post(`/api/recall/sessions/${currentId}/answer`, {answer})); await lists(); });
});
document.querySelectorAll('[data-rating]').forEach(button => button.addEventListener('click', () => {
  if (!currentId || el('assessment').hidden) return;
  return action(async () => { render(await post(`/api/recall/sessions/${currentId}/assessment`, {rating: button.dataset.rating})); await lists(); });
}));
el('refresh').addEventListener('click', () => action(lists));
el('reload-session').addEventListener('click', () => action(async () => { if (currentId) render(await api(`/api/recall/sessions/${currentId}`)); await lists(); }));
async function boot() {
  const id = new URLSearchParams(window.location.search).get('id');
  if (id !== null && !safeId(id)) { el('message').textContent = '잘못된 인출 기록 번호입니다.'; return; }
  if ((selectedQuestion !== null && !safeId(selectedQuestion)) || (id !== null && selectedQuestion !== null)) {
    el('message').textContent = '잘못된 인출 개념 번호 또는 중복된 조회 조건입니다.'; return;
  }
  await action(async () => { if (id !== null) render(await api(`/api/recall/sessions/${Number(id)}`)); await lists(); });
}
boot();
