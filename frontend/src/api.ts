export type Sample = { fixture: string; input: string; expected: string };
export type Lesson = {
  id: string;
  topic: string;
  title: string;
  summary: string;
  goals: string[];
  sections: { title: string; body: string }[];
  example: string;
  output: string;
  pitfall: string;
  checkQuestion: string;
  checkAnswer: string;
  sourceUrl: string;
  sourceLabel: string;
  taskId: number;
  revision: string;
};
export type Task = {
  id: number;
  lessonId: string;
  language: string;
  title: string;
  description: string;
  starter: string;
  samples: Sample[];
  hints: string[];
  totalTests: number;
  revision: string;
};
export type Catalog = { lessons: Lesson[]; tasks: Task[] };
export type History = {
  id: number;
  taskId: number;
  passedTests: number;
  totalTests: number;
  createdAt: string;
};
export type Detail = History & {
  taskSnapshot: string;
  code: string;
  feedback: string;
};
export type Review = { taskId: number; dueDate: string; due: boolean };
export type Result = {
  id: number | null;
  taskId: number;
  passedTests: number;
  totalTests: number;
  correct: boolean;
  feedback: string;
  saved: boolean;
  coachEvidence?: string;
  sampleOutputs?: string[];
  sampleDifference?: {sample:number;line:number;column:number;expectedCodePoint:number|null;actualCodePoint:number|null}|null;
  sampleDiagnostic?: string | null;
};
export type Draft = { code: string; revision: number };
const messages: Record<number, string> = {
  400: "입력 길이와 내용을 확인해 주세요.",
  404: "자료를 찾을 수 없습니다.",
  409: "다른 탭에서 초안이 바뀌었습니다. 현재 코드를 복사한 뒤 화면을 다시 열어 주세요.",
  429: "다른 채점이 진행 중입니다. 잠시 뒤 다시 시도하세요.",
  503: "격리 채점을 실행할 수 없습니다. 채점 설정에서 활성화 여부·Docker·이미지를 확인해 주세요.",
};
export async function api<T>(
  path: string,
  method = "GET",
  body?: unknown,
): Promise<T> {
  const response = await fetch("/api/workbench" + path, {
    method,
    headers:
      body === undefined ? undefined : { "Content-Type": "application/json" },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (!response.ok && (path.startsWith("/guided-learning")||path.startsWith("/progressive-project"))) {
    const errors:Record<number,string>={400:"답안 또는 자기 설명을 확인하세요.",409:"세션 단계가 변경됐거나 새로운 평가 기록이 없습니다. 저장된 세션을 다시 열어 주세요.",429:"다른 요청이 진행 중입니다.",503:"학습 서버 상태를 확인하세요."};
    throw new Error(errors[response.status]||`통합 세션 요청 실패 (${response.status})`);
  }
  if (!response.ok && (path.startsWith("/adaptive-interviews") || path.startsWith("/daily-learning") || path.startsWith("/experts/") || path.startsWith("/study-backup") || path.startsWith("/spring-project"))) {
    const errors:Record<number,string>={400:"요청 내용과 동의를 확인하세요.",409:"현재 학습 단계 또는 질문이 바뀌었습니다. 기록을 다시 열어 주세요.",429:"요청이 진행 중이거나 일일 AI 예산을 모두 사용했습니다.",503:"선택한 기능의 실행 환경이나 모델 설정을 확인하세요."};
    throw new Error(errors[response.status] || `학습 요청 실패 (${response.status})`);
  }
  if (!response.ok && path.startsWith("/grounded/experiment/")) {
    const errors:Record<number,string>={404:"등록되었거나 활성화된 실험이 없습니다.",429:"다른 실험을 실행 중입니다.",503:"실험 실행 환경을 확인하세요. MySQL 실험에는 Docker, mysql:8.4.6 이미지 및 GROUNDED_MYSQL_ENABLED 설정이 필요합니다."};
    throw new Error(errors[response.status]||`실험 요청 실패 (${response.status})`);
  }
  if (!response.ok && path.startsWith("/grounded/")) {
    const errors:Record<number,string>={400:"질문과 분야를 확인하세요.",409:"자료 버전이 변경됐습니다. 다시 검색하세요.",422:"등록된 근거가 부족해 설명하지 않습니다.",502:"AI 응답의 근거 연결을 검증하지 못했습니다.",503:"로컬 Ollama 실행 상태를 확인하세요."};
    throw new Error(errors[response.status]||`근거 요청 실패 (${response.status})`);
  }
  if (!response.ok && path.startsWith("/mysql-course/")) {
    const messages: Record<number,string> = {400:"단일 SELECT/WITH 및 결과 크기 제한을 확인하세요.",409:"학습 자료가 바뀌었습니다. 다시 열어 주세요.",422:"MySQL 쿼리 실행 오류입니다. 문법, 권한, 테이블 및 실행 제한을 확인하세요.",429:"다른 MySQL 실행 중입니다.",503:"전용 MySQL 컨테이너(33316) 및 MYSQL_COURSE_ENABLED 설정을 확인하세요."};
    throw new Error(messages[response.status] || `MySQL 요청 실패 (${response.status})`);
  }
  if (!response.ok && path.startsWith("/coach/")) {
    const coachMessages: Record<number, string> = {
      400: "코드 길이, 질문과 로컬 전송 동의를 확인하세요.",
      409: "채점 결과가 만료되었거나 코드가 달라졌습니다. 다시 실행하거나 결과 없이 분석하세요.",
      429: "로컬 AI가 다른 요청을 처리 중입니다.",
      502: "AI 설명 형식을 확인하지 못했습니다. 다시 시도하세요.",
      503: "Ollama 실행 및 LOCAL_AI_ENABLED 설정을 확인하세요.",
    };
    throw new Error(coachMessages[response.status] || `AI 요청 실패 (${response.status})`);
  }
  if (!response.ok)
    throw new Error(
      messages[response.status] ||
        `요청 실패 (${response.status}). 서버 실행 상태를 확인해 주세요.`,
    );
  const text = await response.text();
  return text ? JSON.parse(text) : (undefined as T);
}
export function cacheKey(id: number) {
  return `java-study:workbench:draft:${id}`;
}
export function readRecovery(id: number): Draft | null {
  try {
    const x = JSON.parse(localStorage.getItem(cacheKey(id)) || "null");
    return x &&
      typeof x.code === "string" &&
      Number.isInteger(x.revision) &&
      x.revision >= 0
      ? x
      : null;
  } catch {
    return null;
  }
}
export function saveRecovery(id: number, draft: Draft) {
  try {
    localStorage.setItem(cacheKey(id), JSON.stringify(draft));
    return true;
  } catch {
    return false;
  }
}
export function clearRecovery(id: number) {
  try {
    localStorage.removeItem(cacheKey(id));
  } catch {
    /* DB draft remains available. */
  }
}
