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
