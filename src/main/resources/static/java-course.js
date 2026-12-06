const $ = id => document.getElementById(id);
const workspace = $('workspace');
const compact = matchMedia('(max-width: 760px)');
const disclosure = document.querySelector('.outline-disclosure');
const modes = { lesson: '개념 읽기', practice: '연습 3문제', ask: '질문하기' };
const kinds = ['직접 구현', '오류 수정', '실무 응용'];
const kindKeys = ['build', 'debug', 'apply'];
const storage = 'study-coach.java-course.v1.';
const maxDraft = 16000;
let catalog, exercises, lessons;
const questionDrafts = new Map();

function el(tag, text, attrs = {}) {
  const node = document.createElement(tag);
  if (text != null) node.textContent = text;
  for (const [name, value] of Object.entries(attrs)) node.setAttribute(name, value);
  return node;
}

function prose(text, className) {
  const node = el('p', null, className ? { class: className } : {});
  node.textContent = text;
  return node;
}

function link(text, href, className, current = false) {
  const node = el('a', text, { href });
  if (className) node.className = className;
  if (current) node.setAttribute('aria-current', 'page');
  return node;
}

function list(items, ordered = false) {
  const node = el(ordered ? 'ol' : 'ul');
  node.append(...items.map(item => el('li', item)));
  return node;
}

function block(title, ...children) {
  const node = el('section', null, { class: 'section' });
  node.append(el('h3', title), ...children);
  return node;
}

function reveal(title, ...children) {
  const details = el('details', null, { class: 'solution' });
  const body = el('div', null, { class: 'reveal' });
  body.append(...children);
  details.append(el('summary', title), body);
  return details;
}

function codeBox(label, text) {
  const figure = el('figure', null, { class: 'code-box', translate: 'no' });
  const pre = el('pre', null, { tabindex: '0', 'aria-label': label });
  pre.append(el('code', text));
  figure.append(el('figcaption', label), pre);
  return figure;
}

function read(key) {
  try { return localStorage.getItem(storage + key); }
  catch { return null; }
}

function write(key, value) {
  try { localStorage.setItem(storage + key, value); return true; }
  catch {
    const notice = $('notice');
    notice.hidden = false;
    notice.textContent = '이 브라우저에 저장할 수 없어요. 창을 닫기 전에 작성한 내용을 따로 복사해 주세요.';
    return false;
  }
}

function route(id, mode = 'lesson', exercise = '') {
  return '#' + id + (mode === 'lesson' ? '' : '/' + mode) + (exercise ? '/' + exercise : '');
}

function relatedLinks(ids) {
  const node = el('div', null, { class: 'inline-links' });
  for (const id of ids) {
    const lesson = lessons.get(id);
    if (lesson) node.append(link(lesson.title, route(id)));
  }
  return node;
}

function sourceLinks(lesson) {
  const node = el('ul');
  for (const [label, href] of lesson.sources) {
    const item = el('li');
    item.append(link(label, href));
    node.append(item);
  }
  return node;
}

function outline(active) {
  const nav = $('outline');
  const count = catalog.lessons.filter(lesson => read('done.' + lesson.id) === '1').length;
  $('progress').value = count;
  $('progress-label').textContent = `${count} / ${catalog.lessons.length} 완료`;
  nav.replaceChildren();
  catalog.chapters.forEach((chapter, index) => {
    const section = el('div', null, { class: 'chapter' });
    section.append(el('h3', `${index + 1}. ${chapter}`));
    for (const lesson of catalog.lessons.filter(entry => entry.part === index)) {
      const item = link(lesson.short, route(lesson.id), '', active === lesson.id);
      item.prepend(el('small', lesson.number, { 'aria-hidden': 'true' }));
      if (read('done.' + lesson.id) === '1') item.append(el('small', '✓', { role: 'img', 'aria-label': '완료' }));
      section.append(item);
    }
    nav.append(section);
  });
  const summit = el('div', null, { class: 'chapter' });
  summit.append(link('미니 프로젝트: 재고 예약기', route('project'), '', active === 'project'));
  nav.append(summit);
}

function reading(body, lesson) {
  const principle = el('section', null, { class: 'principle' });
  principle.append(el('h3', '핵심 원리'), prose(lesson.takeaway, 'kicker'), list(lesson.principle, true));
  const specimen = block('실행 전에 결과 예측하기', prose(lesson.predict));
  if (lesson.members) specimen.append(codeBox('클래스 또는 메서드 정의', lesson.members));
  specimen.append(codeBox('main에서 실행', lesson.code),
    reveal('실행 결과와 이유 보기', codeBox('콘솔 출력', lesson.output), prose(lesson.trace)),
    reveal('그대로 실행할 전체 코드 보기', prose('이 코드를 Main.java로 저장하면 Java 21에서 실행할 수 있어요. 이 화면에서는 직접 실행하지 않아요.'),
      codeBox('Main.java', completeExample(lesson))));
  body.append(principle, specimen, block('흔한 오해와 반례', prose(lesson.pitfall)),
    block('실무에서 어떻게 쓸까요?', list(lesson.uses)),
    block('같이 공부하면 좋은 단원', relatedLinks(lesson.related)),
    block('Java 21 공식 문서', sourceLinks(lesson)),
    block('직접 확인하기', prose('개념을 설명할 수 있다면 이번에는 처음 보는 입력에도 적용해 보세요.'),
      link('이 단원의 연습 문제 풀기', route(lesson.id, 'practice'), 'button')));
}

function completeExample(lesson) {
  const indent = (text, n) => text.split('\n').map(line => line ? ' '.repeat(n) + line : '').join('\n');
  const members = lesson.members ? `${indent(lesson.members, 4)}\n\n` : '';
  return `import java.io.*;\nimport java.util.*;\n\npublic class Main {\n${members}    public static void main(String[] args) throws Exception {\n${indent(lesson.code, 8)}\n    }\n}`;
}

function practice(body, lesson, exerciseKey) {
  const isProject = lesson.id === 'project';
  const index = Math.max(0, kindKeys.indexOf(exerciseKey));
  const problem = isProject ? exercises.project : exercises[lesson.id][index];
  if (!isProject) {
    const navigation = el('nav', null, { class: 'row exercise-nav', 'aria-label': '문제 유형' });
    kinds.forEach((kind, i) => navigation.append(link(kind, route(lesson.id, 'practice', kindKeys[i]),
      'button secondary', i === index)));
    body.append(navigation);
  }
  const draftId = isProject ? 'project' : lesson.id + '.' + kindKeys[index];
  const practiceCard = el('section', null, { class: 'exercise-card' });
  practiceCard.append(el('h3', isProject ? '예약기의 성공과 실패 조건' : problem.title), prose(problem.task));
  if (problem.starter) practiceCard.append(codeBox(isProject ? '시작 코드' : '문제가 있는 코드', problem.starter));
  practiceCard.append(el('h4', '확인할 입력과 결과'), list(problem.cases));
  if (!isProject && index === 0) {
    const taskId = 3101 + catalog.lessons.findIndex(item => item.id === lesson.id);
    practiceCard.append(link('워크벤치에서 구현 문제 자동 채점하기 ↗', '/learn/#/practice/' + taskId, 'button'));
  }
  const label = el('label', '내 풀이 초안', { class: 'draft-label', for: 'draft' });
  const draft = el('textarea', null, {
    id: 'draft', name: 'draft', class: 'draft-area', maxlength: String(maxDraft), autocomplete: 'off',
    spellcheck: 'false', 'aria-describedby': 'draft-note', placeholder: '예: 예상 결과와 처음 떠오른 구현을 적어 보세요…',
  });
  draft.value = read('draft.' + draftId) ?? '';
  const note = el('p', '초안은 이 브라우저에만 자동으로 저장돼요. 이 화면에서 코드를 실행하거나 자동 채점하지 않아요.',
    { class: 'muted small', id: 'draft-note' });
  const saved = el('span', null, { class: 'muted small', role: 'status' });
  let lastSaveSucceeded = true;
  draft.addEventListener('input', () => {
    lastSaveSucceeded = write('draft.' + draftId, draft.value);
    saved.textContent = lastSaveSucceeded ? '초안을 저장했어요.' : '초안을 저장하지 못했어요.';
  });
  draft.addEventListener('blur', () => {
    if (!lastSaveSucceeded && draft.value) saved.textContent = '이 초안을 보관하려면 따로 복사해 주세요.';
  });
  practiceCard.append(label, draft, note, saved);
  body.append(practiceCard, block('막혔을 때 한 단계씩', ...problem.hints.map((hint, i) =>
    reveal(`힌트 ${i + 1} 보기`, prose(hint)))), block('내 풀이와 비교하기',
    reveal('참고 풀이와 점검 기준 보기', prose(problem.solution),
      ...(problem.code ? [codeBox('참고 코드', problem.code)] : []), el('h4', '스스로 확인할 기준'), list(problem.checks))));
  if (isProject) body.append(block('실무로 이어 보기',
    prose('실제 서비스에서는 두 사람이 같은 재고를 동시에 볼 수 있어요. 재고 확인과 차감, 주문 기록을 한 저장 단위로 묶지 않으면 메모리 예제와 다른 결과가 날 수 있어요.'),
    relatedLinks(['invariants', 'collections', 'exception-boundaries'])));
  else body.append(block('이유가 궁금하다면', link('이 단원에서 질문하기', route(lesson.id, 'ask'), 'button secondary')));
}

function render(focus = false) {
  const [id, mode, exercise] = location.hash.slice(1).split('/');
  if (id === 'main' && focus) return; // Skip link points to the actual landmark.
  const project = id === 'project';
  const lesson = project ? { id, title: exercises.project.title, deck: '객체 설계, 상품 집계, 실패 처리까지 하나의 예약 흐름으로 엮어요.' }
    : lessons.get(id) ?? lessons.get(read('lastLesson')) ?? catalog.lessons[0];
  const view = Object.hasOwn(modes, mode) ? mode : 'lesson';
  if (!project && read('lastLesson') !== lesson.id) {
    try { localStorage.setItem(storage + 'lastLesson', lesson.id); } catch { /* optional resume */ }
  }
  outline(lesson.id);
  const article = el('article', null, { class: 'lesson', 'aria-labelledby': 'lesson-title' });
  const header = el('header', null, { class: 'lesson-head' });
  const title = el('h2', lesson.title, { id: 'lesson-title', tabindex: '-1' });
  header.append(prose(project ? '통합 실습' : `단원 ${lesson.number} / ${catalog.chapters[lesson.part]}`, 'lesson-index'),
    title, prose(lesson.deck, 'deck'));
  if (!project) {
    const links = el('nav', null, { class: 'modes', 'aria-label': '단원 학습 방식' });
    for (const [key, name] of Object.entries(modes)) links.append(link(name, route(lesson.id, key), '', view === key));
    header.append(links);
  }
  const body = el('div', null, { class: 'lesson-body' });
  if (project || view === 'practice') practice(body, lesson, exercise);
  else if (view === 'ask') questions(body, lesson);
  else reading(body, lesson);
  article.append(header, body, footer(lesson));
  workspace.replaceChildren(article);
  if (focus) {
    if (compact.matches) disclosure.open = false;
    title.focus({ preventScroll: true });
    article.scrollIntoView({ block: 'start' });
  }
}

function footer(lesson) {
  const foot = el('footer', null, { class: 'lesson-foot' });
  if (lesson.id === 'project') {
    foot.append(link('실패 설계와 복구 단원으로', route('exception-boundaries')));
    return foot;
  }
  const key = 'done.' + lesson.id;
  const button = el('button', '완료 표시', { type: 'button', class: 'button secondary', 'aria-pressed': 'false' });
  const label = el('span', null, { role: 'status', class: 'small muted' });
  const update = () => {
    const done = read(key) === '1';
    button.setAttribute('aria-pressed', String(done));
    label.textContent = done ? '완료했어요.' : '';
  };
  update();
  button.addEventListener('click', () => {
    if (write(key, read(key) === '1' ? '0' : '1')) { update(); outline(lesson.id); }
  });
  const row = el('div', null, { class: 'row' });
  row.append(button, label);
  const next = catalog.lessons[Number(lesson.number)];
  foot.append(row, next ? link(`다음: ${next.short}`, route(next.id)) : link('미니 프로젝트 시작하기', route('project')));
  return foot;
}

function normalized(value) {
  return value.normalize('NFKC').toLocaleLowerCase('ko').replace(/[^\p{L}\p{N}]+/gu, '');
}

function matchingFaqs(question, active) {
  const key = normalized(question);
  if (!key) return [];
  return catalog.lessons.flatMap(lesson => lesson.faq.map(faq => {
    const exact = key === normalized(faq.q);
    const scores = faq.aliases.map(normalized).filter(alias => alias.length >= 3 && key.includes(alias));
    const longest = Math.max(0, ...scores.map(alias => alias.length));
    return { lesson, faq, score: exact ? 1000 : longest ? longest * 3 + scores.length + Number(active === lesson.id) : 0 };
  })).filter(entry => entry.score > 0).sort((a, b) => b.score - a.score).slice(0, 3);
}

function answerBlock(answer) {
  const node = el('div', null, { class: 'answer-block' });
  for (const [label, key] of [['결론', 'conclusion'], ['동작 원리', 'reason'], ['예제와 반례', 'example'],
    ['실무 적용', 'application'], ['답변이 다루는 범위', 'limits']]) {
    if (answer[key]) node.append(el('h4', label), prose(answer[key]));
    if (key === 'example' && answer.code) node.append(codeBox('참고 코드 · 실행되지 않아요', answer.code));
  }
  return node;
}

function questions(body, lesson) {
  const form = el('form', null, { class: 'question-form' });
  const input = el('textarea', null, { id: 'question-input', name: 'question', class: 'question-area',
    autocomplete: 'off', maxlength: '1000', minlength: '5', required: '', 'aria-describedby': 'question-help',
    placeholder: `예: ${lesson.faq[0].q.slice(0, -1)}…` });
  input.value = questionDrafts.get(lesson.id) ?? '';
  const submit = el('button', '관련 답변 찾기', { class: 'button', type: 'submit' });
  const ai = el('button', '로컬 AI에 직접 질문하기', { class: 'button secondary', type: 'button', hidden: '' });
  const aiNote = prose('로컬 AI 상태를 확인하는 중이에요…', 'muted small');
  const status = el('p', null, { class: 'feedback', role: 'status' });
  const aiStatus = el('p', null, { class: 'feedback', role: 'status' });
  const results = el('div', null, { class: 'search-results' });
  const localResult = el('div');
  const row = el('div', null, { class: 'row' });
  row.append(submit, ai);
  form.append(el('label', '이 단원에 대해 궁금한 점', { class: 'question-label', for: 'question-input' }),
    input, el('p', '비밀번호나 개인정보는 쓰지 마세요. 5~1,000자로 적어 주세요.', { id: 'question-help', class: 'muted small' }),
    row, aiNote, status);

  const curated = lesson.faq.map(faq => reveal(faq.q, answerBlock(faq),
    el('h4', '공식 근거 더 읽기'), sourceLinks(lesson)));
  const historyContent = el('div');
  const history = reveal('이 단원의 로컬 AI 질문 기록 보기', historyContent);
  const label = el('h3', '질문과 답변');
  body.append(label, prose('자주 막히는 질문은 직접 작성한 답변에서 먼저 찾아요. 준비된 답변 검색은 AI를 사용하지 않아요.'),
    form, results, aiStatus, localResult,
    block('이 단원에서 자주 묻는 질문', ...curated),
    block('더 살펴보기', relatedLinks(lesson.related), sourceLinks(lesson)),
    block('내 질문 기록', prose('로컬 AI의 성공 답변만 이 앱을 실행한 컴퓨터에 저장돼요. 여기서는 최근 10개를 볼 수 있어요.', 'small muted'), history));

  async function loadHistory() {
    historyContent.replaceChildren(prose('기록을 불러오는 중이에요…'));
    try {
      const rows = await json(`/api/java-course/tutor/history?lessonId=${lesson.id}`);
      if (!history.isConnected) return;
      historyContent.replaceChildren();
      if (!rows.length) historyContent.append(prose('이 단원에는 아직 저장된 AI 답변이 없어요.'));
      for (const row of rows) historyContent.append(reveal(row.question,
        prose(`로컬 AI 참고 답변 · ${row.model}`, 'small muted'), answerBlock(row.answer), sourceLinks(lesson)));
    } catch {
      historyContent.replaceChildren(prose('기록을 불러오지 못했어요. 목록을 닫았다가 다시 열어 주세요.'));
    }
  }
  history.addEventListener('toggle', () => { if (history.open) void loadHistory(); });
  json('/api/java-course/tutor/status').then(({ enabled }) => {
    ai.hidden = !enabled;
    aiNote.textContent = enabled
      ? '이 버튼을 눌렀을 때만 질문과 학습 자료를 이 앱을 실행한 컴퓨터의 로컬 AI로 보내요. 외부 AI로 보내지 않아요.'
      : '로컬 AI가 꺼져 있어요. 준비된 답변과 관련 단원은 계속 볼 수 있어요.';
  }).catch(() => { aiNote.textContent = '로컬 AI 상태를 확인하지 못했어요. 준비된 답변은 계속 볼 수 있어요.'; });

  function validQuestion() {
    const question = input.value.trim();
    if (question.length < 5) {
      status.textContent = '질문을 5자 이상 적어 주세요.';
      input.focus();
      return null;
    }
    return question;
  }
  input.addEventListener('input', () => questionDrafts.set(lesson.id, input.value));
  form.addEventListener('submit', event => {
    event.preventDefault();
    const question = validQuestion();
    if (!question) return;
    const matches = matchingFaqs(question, lesson);
    results.replaceChildren();
    status.textContent = matches.length ? `관련 준비 답변을 ${matches.length}개 찾았어요.`
      : '맞는 준비 답변을 찾지 못했어요. 범위를 좁히거나 아래 관련 단원에서 이어서 찾아보세요.';
    if (!matches.length) {
      results.append(relatedLinks([lesson.id, ...lesson.related]));
      return;
    }
    results.append(prose('질문과 비슷한 내용을 골랐어요. 아래 내용은 입력한 질문에 맞춰 새로 생성한 답이 아니에요.', 'small muted'));
    for (const { faq, lesson: match } of matches) results.append(reveal(`${match.short}: ${faq.q}`,
      answerBlock(faq), link('관련 단원 읽기', route(match.id)), el('h4', '공식 근거 더 읽기'), sourceLinks(match)));
    results.querySelector('details').open = true;
  });
  ai.addEventListener('click', async () => {
    if (ai.hidden || ai.disabled) return;
    const question = validQuestion();
    if (!question) return;
    ai.disabled = true;
    ai.textContent = '로컬 AI 답변 중…';
    aiStatus.textContent = '로컬 AI가 답변하고 있어요. 모델이 처음 열릴 때는 더 오래 걸릴 수 있어요.';
    localResult.replaceChildren();
    try {
      const response = await fetch('/api/java-course/tutor', { method: 'POST',
        headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ lessonId: lesson.id, question }) });
      if (!response.ok) {
        aiStatus.textContent = response.status === 429 ? '로컬 AI가 다른 질문에 답하고 있어요. 잠시 뒤 다시 시도해 주세요.'
          : response.status === 422 ? '이 과정의 내용만으로는 답변이 어려워요. 질문 범위를 좁히거나 관련 단원을 확인해 주세요.'
          : '로컬 AI 답변을 받지 못했어요. 실행 상태를 확인한 뒤 다시 시도하거나 준비된 답변을 찾아보세요.';
        return;
      }
      const row = await response.json();
      aiStatus.textContent = '로컬 AI 답변을 받았어요.';
      localResult.replaceChildren(block('로컬 AI 참고 답변', prose(row.question),
        prose('학습 자료를 바탕으로 생성했어요. 틀릴 수 있으며 공식 문서로 검증된 답변은 아니에요.', 'small muted'),
        answerBlock(row.answer), el('h4', '이 단원의 공식 근거 더 읽기'), sourceLinks(lesson)));
      if (history.open) void loadHistory();
    } catch {
      aiStatus.textContent = '답변을 받지 못했어요. 입력은 그대로 있으니 잠시 뒤 다시 시도해 주세요.';
    } finally {
      ai.disabled = false;
      ai.textContent = '로컬 AI에 직접 질문하기';
    }
  });
}

async function json(url, options) {
  const response = await fetch(url, options);
  if (!response.ok) throw new Error('Load failed');
  return response.json();
}

Promise.all([json('/java-course.json'), json('/java-exercises.json')]).then(([reference, practiceBank]) => {
  catalog = reference;
  exercises = practiceBank;
  catalog.lessons.forEach((lesson, index) => { lesson.number = String(index + 1).padStart(2, '0'); });
  lessons = new Map(catalog.lessons.map(lesson => [lesson.id, lesson]));
  disclosure.open = !compact.matches;
  compact.addEventListener('change', event => { disclosure.open = !event.matches; });
  window.addEventListener('hashchange', () => render(true));
  render();
}).catch(() => workspace.replaceChildren(prose('학습 자료를 불러오지 못했어요. 새로고침해서 다시 시도해 주세요.')));
