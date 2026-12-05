import React from "react";
import { it, expect, vi, afterEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { App } from "./main";
vi.mock("@uiw/react-codemirror", () => ({
  default: ({
    value,
    onChange,
    editable,
  }: {
    value: string;
    onChange: (s: string) => void;
    editable: boolean;
  }) => (
    <textarea
      aria-label="코드 입력"
      value={value}
      disabled={!editable}
      onChange={(e) => onChange(e.target.value)}
    />
  ),
}));
const lesson = {
  id: "string-value",
  topic: "JAVA",
  title: "문자열 비교",
  summary: "값을 비교합니다.",
  goals: ["equals 사용"],
  sections: [{ title: "개념", body: "학습 내용" }],
  example: "example",
  output: "true",
  pitfall: "참조 주의",
  checkQuestion: "같을까요?",
  checkAnswer: "내용을 비교합니다.",
  sourceUrl: "https://docs.oracle.com",
  sourceLabel: "Java 21",
  taskId: 1101,
  revision: "1",
};
const task = {
  id: 1101,
  lessonId: "string-value",
  language: "JAVA",
  title: "문자열 코딩",
  description: "두 줄 비교",
  starter: "public class Main {}",
  samples: [{ fixture: "", input: "a\na", expected: "SAME" }],
  hints: ["첫 힌트", "둘째 힌트"],
  totalTests: 2,
  revision: "1",
};
function mockApi(failProgress = false) {
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string) => {
      if (url.endsWith("/progress") && failProgress)
        return new Response("", { status: 500 });
      const data = url.endsWith("/catalog")
        ? { lessons: [lesson], tasks: [task] }
        : url.includes("/drafts/")
          ? { code: "public class Main {}", revision: 0 }
          : url.endsWith("/status")
            ? { enabled: false }
            : [];
      return new Response(JSON.stringify(data), { status: 200 });
    }),
  );
}
afterEach(() => {
  location.hash = "";
  vi.unstubAllGlobals();
});
it("shows actual empty state and linked learning route", async () => {
  location.hash = "#/home";
  mockApi();
  render(<App />);
  expect(
    await screen.findByRole("heading", { name: "개념과 실습을 함께" }),
  ).toBeInTheDocument();
  expect(
    screen.getByRole("link", { name: "개념부터 시작하기 →" }),
  ).toHaveAttribute("href", "#/books/string-value");
});
it("shows reader and connected coding route", async () => {
  location.hash = "#/books/string-value";
  mockApi();
  render(<App />);
  expect(
    await screen.findByRole("heading", { name: "문자열 비교" }),
  ).toBeInTheDocument();
  expect(
    screen.getByRole("link", { name: "직접 코딩해 보기 →" }),
  ).toHaveAttribute("href", "#/practice/1101");
});
it("allows editing but disables execution when grading is off", async () => {
  location.hash = "#/practice/1101";
  mockApi();
  render(<App />);
  const editor = await screen.findByRole("textbox", { name: "코드 입력" });
  expect(editor).toBeEnabled();
  expect(screen.getByRole("button", { name: "예제 실행" })).toBeDisabled();
  expect(
    screen.getByRole("button", { name: "전체 테스트 제출" }),
  ).toBeDisabled();
  fireEvent.change(editor, { target: { value: "unfinished" } });
  expect(localStorage.getItem("java-study:workbench:draft:1101")).toContain(
    "unfinished",
  );
});
it("reports failed progress instead of inventing counts", async () => {
  location.hash = "#/home";
  mockApi(true);
  render(<App />);
  await waitFor(() =>
    expect(screen.getByRole("alert")).toHaveTextContent("개념 읽기 기록"),
  );
});
it("does not open a wrong task for unknown routes", async () => {
  location.hash = "#/practice/999";
  mockApi();
  render(<App />);
  expect(
    await screen.findByRole("heading", { name: "자료를 찾을 수 없습니다." }),
  ).toBeInTheDocument();
  expect(screen.queryByRole("textbox")).not.toBeInTheDocument();
});
it("keeps code while reading concepts and revealing staged help", async () => {
  location.hash = "#/practice/1101";
  mockApi();
  render(<App />);
  const editor = await screen.findByRole("textbox", { name: "코드 입력" });
  fireEvent.change(editor, { target: { value: "keep my code" } });
  fireEvent.click(screen.getByRole("button", { name: "개념 다시 읽기" }));
  expect(screen.getByText("학습 내용")).toBeInTheDocument();
  expect(editor).toHaveValue("keep my code");
  fireEvent.click(screen.getByRole("button", { name: "막혔어요" }));
  expect(screen.queryByText("첫 힌트")).not.toBeInTheDocument();
  fireEvent.click(screen.getByRole("button", { name: "다음 힌트 보기" }));
  expect(screen.getByText("첫 힌트")).toBeInTheDocument();
  expect(screen.queryByText("둘째 힌트")).not.toBeInTheDocument();
  expect(editor).toHaveValue("keep my code");
});
it("searches lesson body and handles zero matches", async () => {
  location.hash = "#/books";
  mockApi();
  render(<App />);
  const search = await screen.findByRole("searchbox");
  fireEvent.change(search, { target: { value: "no-match" } });
  expect(screen.getByRole("status")).toHaveTextContent("검색 결과가 없습니다");
  fireEvent.change(search, { target: { value: "학습 내용" } });
  expect(
    screen.getByRole("heading", { name: "문자열 비교" }),
  ).toBeInTheDocument();
});

it("requires a deliberate local AI request, preserves code, and clears stale explanation on edit", async () => {
  location.hash = "#/practice/1101";
  const calls = vi.fn(async (url: string, init?: RequestInit) => {
    const answer = { observation: "정적 관찰", reason: "비교 원리", whyLearn: "개념 학습 목적", whyUse: "선택 이유",
      backend: "상품 코드 비교", aiEra: "AI 코드의 반례를 검사", nextStep: "다시 실행",
      transferQuestion: "null이면?", limits: "실행하지 않음" };
    const data = url.endsWith("/coach/status") ? { enabled: true }
      : url.endsWith("/coach/review") ? { model: "qwen3:4b", serverObservation: null,
        sourceLabel: "Java 21", sourceUrl: "https://docs.oracle.com", answer }
      : url.endsWith("/catalog") ? { lessons: [lesson], tasks: [task] }
      : url.includes("/drafts/") ? { code: "public class Main {}", revision: 0 }
      : url.endsWith("/status") ? { enabled: false } : [];
    return new Response(JSON.stringify(data), { status: 200 });
  });
  vi.stubGlobal("fetch", calls);
  render(<App />);
  const editor = await screen.findByRole("textbox", { name: "코드 입력" });
  fireEvent.change(editor, { target: { value: "my own code" } });
  fireEvent.click(screen.getByRole("button", { name: "AI 코드 코치 열기" }));
  const ask = screen.getByRole("button", { name: "내 코드 분석 요청" });
  expect(ask).toBeDisabled();
  expect(calls.mock.calls.filter(([url]) => url.endsWith("/coach/review"))).toHaveLength(0);
  fireEvent.click(screen.getByRole("checkbox", { name: /내 PC의 Ollama/ }));
  await waitFor(() => expect(ask).toBeEnabled());
  fireEvent.click(ask);
  expect(await screen.findByText("AI 코드의 반례를 검사")).toBeInTheDocument();
  const posts = calls.mock.calls.filter(([url]) => url.endsWith("/coach/review"));
  expect(posts).toHaveLength(1);
  expect(JSON.parse(String(posts[0][1]?.body))).toMatchObject({ code: "my own code", taskId: 1101, consentToLocalAI: true, mode: "hint" });
  expect(editor).toHaveValue("my own code");
  fireEvent.change(editor, { target: { value: "revised code" } });
  expect(screen.queryByText("AI 코드의 반례를 검사")).not.toBeInTheDocument();
  expect(screen.getByRole("button", { name: "AI 코드 코치 열기" })).toBeInTheDocument();
});
