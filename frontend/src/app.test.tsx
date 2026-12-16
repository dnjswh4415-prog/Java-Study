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
      const data = url.endsWith("/daily-learning") ? {day:"2026-12-06",plan:null,marks:[],targets:[],dueReviews:0,focusStats:{completedToday:0,plannedFocusMinutesToday:0,completedLast7Days:0,plannedFocusMinutesLast7Days:0},focusSession:null,budgets:[],activity:[],notice:"자기 기록"} : url.endsWith("/catalog")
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
    await screen.findByText("기존 개념서 및 학습 기록 바로가기"),
  ).toBeInTheDocument();
  fireEvent.click(screen.getByText("기존 개념서 및 학습 기록 바로가기"));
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
  const search = await screen.findByRole("searchbox",{name:"개념 찾아 읽기"});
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

it("shows learning evidence without invented scores and filters by domain", async ()=>{
  location.hash="#/insights";
  const next={label:"직접 구현",href:"#/practice/1101",reason:"코딩 미통과 신호"};
  const javaConcept={key:"JAVA_EQUALS",domain:"JAVA",title:"문자열 근거",read:false,olderSubmissions:0,modes:[{mode:"CODING",label:"코딩 제출",events:2,distinctItems:1,unresolvedItems:1,unknownItems:0,due:false,latestOutcome:"NOT_PASS",latestAt:"2026-12-05T10:00:00"}],status:"REVISIT",priority:0,next,whyLearn:"값 비교",application:"상품 비교",aiEra:"AI 코드 검증"};
  const dbConcept={...javaConcept,key:"DB_HAVING",domain:"DB",title:"집계 근거",modes:[],status:"UNOBSERVED",priority:3};
  const counts={practiceAttempts:0,diagnosticItems:0,recallAssessments:0,codingSubmissions:2,readingMarks:0,conceptAiQuestions:0,courseAiQuestions:0,attemptAiExplanations:0,legacyCodingSubmissions:0};
  vi.stubGlobal("fetch",vi.fn(async(url:string)=>{
    const data=url.endsWith("/insights")?{asOf:"2026-12-05T10:00:00",counts,concepts:[javaConcept,dbConcept],recommendations:[javaConcept]}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[];
    return new Response(JSON.stringify(data),{status:200});
  }));
  render(<App/>);
  expect(await screen.findByText("집계 근거")).toBeInTheDocument();
  fireEvent.change(screen.getByLabelText("학습 분야"),{target:{value:"JAVA"}});
  expect(screen.queryByText("집계 근거")).not.toBeInTheDocument();
  expect(screen.getAllByText("문자열 근거").length).toBe(2);
  expect(screen.getAllByRole("link",{name:/직접 구현/})[0]).toHaveAttribute("href","#/practice/1101");
  expect(screen.getByText(/기록 2건 · 최근 항목 1개/)).toBeInTheDocument();
});
it("does not replace a failed insights request with an empty learner profile",async()=>{
  location.hash="#/insights";
  vi.stubGlobal("fetch",vi.fn(async(url:string)=>url.endsWith("/insights")?new Response("",{status:503}):new Response(JSON.stringify(url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[]),{status:200})));
  render(<App/>);
  expect(await screen.findByText(/학습 기록을 불러오지 못했습니다/)).toBeInTheDocument();
  expect(screen.queryByText("학습 활동 기록")).not.toBeInTheDocument();
});

it("opens Spring lesson, predicts before checking and keeps reading separate",async()=>{
 location.hash="#/spring/ioc";
 const u={id:"ioc",title:"IoC 실습",whyLearn:"학습 이유",whyUse:"선택 이유",mechanism:"동작 원리",code:"new Service(fake)",application:"실무",aiEra:"AI 코드 검증",pitfall:"주의",prompt:"결과는?",options:["A","B","C"],exercise:"실습",verify:"PlainJavaLabTest",sourceUrl:"https://docs.spring.io/",revision:"v1",read:false,latest:null};
 const fetcher=vi.fn(async(url:string,init?:RequestInit)=>{
 if(url.endsWith("/spring-course/ioc/answer"))return new Response(JSON.stringify({choice:1,correct:true,attempts:1,explanation:"근거 해설"}));
 if(url.endsWith("/spring-course/ioc/read"))return new Response(null,{status:204});
 return new Response(JSON.stringify(url.endsWith("/spring-course")?[u]:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[]));
 });
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 expect(await screen.findByRole("heading",{name:"IoC 실습"})).toBeInTheDocument();
 const submit=screen.getByRole("button",{name:"예측 제출 및 해설 보기"});
 expect(submit).toBeDisabled();expect(screen.queryByText("근거 해설")).not.toBeInTheDocument();
 fireEvent.click(screen.getByRole("radio",{name:"B"}));fireEvent.click(submit);
 expect(await screen.findByText("근거 해설")).toBeInTheDocument();
 expect(screen.getByRole("button",{name:"읽었다고 표시"})).toBeEnabled();
 expect(fetcher.mock.calls.filter(([url])=>url.endsWith("/spring-course/ioc/answer"))).toHaveLength(1);
 fireEvent.click(screen.getByRole("button",{name:"읽었다고 표시"}));
 expect(await screen.findByRole("button",{name:"읽기 표시 완료"})).toBeDisabled();
});

it("uses MySQL execution only on deliberate click and clears previous result after editing",async()=>{
 location.hash="#/mysql/select";
 const u={id:"select",title:"MySQL SELECT 실습",whyLearn:"목적",whyUse:"선택",mechanism:"원리",code:"SELECT name FROM products",application:"실무",aiEra:"AI 검증",pitfall:"주의",exercise:"SQL 작성",starter:"SELECT id FROM products",sourceUrl:"https://dev.mysql.com/",verify:"select",revision:"v1"};
 const fetcher=vi.fn(async(url:string,init?:RequestInit)=>{
 if(url.endsWith("/mysql-course/select/run"))return new Response(JSON.stringify({passed:1,total:1,saved:false,actual:[["1"]],expected:[["1"]],feedback:"공개 데이터 통과"}));
 return new Response(JSON.stringify(url.endsWith("/mysql-course")?{enabled:true,units:[{unit:u,read:false,latest:null,gradable:true}]}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[]));
 });
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const sql=await screen.findByRole("textbox",{name:"SQL 작성"});
 expect(fetcher.mock.calls.filter(([url])=>url.endsWith("/run"))).toHaveLength(0);
 fireEvent.change(sql,{target:{value:"SELECT 1"}});
 fireEvent.click(screen.getByRole("button",{name:"공개 데이터 실행"}));
 expect(await screen.findByText("1/1 · 공개 데이터 통과")).toBeInTheDocument();
 expect(fetcher.mock.calls.filter(([url])=>url.endsWith("/run"))).toHaveLength(1);
 fireEvent.change(sql,{target:{value:"SELECT 2"}});
 expect(screen.queryByText("1/1 · 공개 데이터 통과")).not.toBeInTheDocument();
});

it("loads unified review records and filters by assessment type",async()=>{
 location.hash="#/reviews-all";
 const list=[{type:"MYSQL",id:"select",title:"MySQL 복습 예시",href:"#/mysql/select",dueAt:"2026-12-05T00:00:00",due:true,attempts:2,note:"최근 통과"},{type:"SPRING",id:"ioc",title:"Spring 복습 예시",href:"#/spring/ioc",dueAt:"2026-12-07T00:00:00",due:false,attempts:1,note:"최근 정답"}];
 vi.stubGlobal("fetch",vi.fn(async(url:string)=>new Response(JSON.stringify(url.endsWith("/unified-reviews")?list:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[]))));
 render(<App/>);expect(await screen.findByText("MySQL 복습 예시")).toBeInTheDocument();
 fireEvent.click(screen.getByRole("checkbox",{name:"기한 도래만"}));expect(screen.queryByText("Spring 복습 예시")).not.toBeInTheDocument();
 expect(screen.getByRole("link",{name:/MySQL 복습 예시/})).toHaveAttribute("href","#/mysql/select");
});

it("searches versioned evidence without automatically invoking AI",async()=>{
 location.hash="#/grounded";
 const card={id:"M84-EXPLAIN",domain:"MYSQL",version:"MySQL 8.4",title:"실제 근거",url:"https://dev.mysql.com/doc/refman/8.4/en/explain-output.html",evidence:"예상 행 수",practice:"검증 실습",checkedOn:"2026-12-05"};
 const fetcher=vi.fn(async(url:string)=>new Response(JSON.stringify(url.endsWith("/grounded/status")?{enabled:true}:url.includes("/grounded/search?")?{corpusVersion:"grounded-v1",status:"MATCH",sources:[card],notice:"검색 결과"}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const input=await screen.findByRole("textbox",{name:"공부하고 싶은 질문"});
 fireEvent.change(screen.getByLabelText("기술 범위"),{target:{value:"MYSQL"}});
 fireEvent.change(input,{target:{value:"EXPLAIN"}});
 fireEvent.click(screen.getByRole("button",{name:"공식 근거 검색"}));
 expect(await screen.findByText("실제 근거")).toBeInTheDocument();
 expect(screen.getByRole("button",{name:"근거 기반 설명 요청"})).toBeDisabled();
 expect(fetcher.mock.calls.filter(([url])=>url.endsWith("/grounded/explain"))).toHaveLength(0);
 fireEvent.change(input,{target:{value:"MVCC"}});
 expect(screen.queryByText("실제 근거")).not.toBeInTheDocument();
});

it("allows explicit EXPLAIN for SELECT and sends actual plan opt-in only on submit",async()=>{
 const {MysqlCoach}=await import("./MysqlCoach");
 const fetcher=vi.fn(async(url:string,options?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/status")?{enabled:true}:{model:"test",sourceUrl:"https://dev.mysql.com/",answer:{observation:"계획 확인"},plan:{dataset:"course_a",version:"8.4.6",rows:[{key:"PRIMARY"}]}})));
 vi.stubGlobal("fetch",fetcher);
 render(<MysqlCoach unitId="select" revision="mysql84-v1" sql=" SELECT id FROM products"/>);
 await waitFor(()=>expect(screen.queryByText("로컬 Ollama 설정을 확인하세요. 기본 학습은 계속 가능합니다.")).not.toBeInTheDocument());
 const plan=screen.getByRole("checkbox",{name:/실제 MySQL EXPLAIN 포함/});
 expect(plan).toBeEnabled();fireEvent.click(plan);
 fireEvent.click(screen.getByRole("checkbox",{name:/로컬 전용 Ollama/}));
 fireEvent.click(screen.getByRole("button",{name:"MySQL 코드 분석 요청"}));
 expect(await screen.findByText(/서버에서 받은 실제 EXPLAIN/)).toBeInTheDocument();
 const request=fetcher.mock.calls.find(([url])=>url.endsWith("/review"));
 expect(JSON.parse(String(request?.[1]?.body)).includeExplain).toBe(true);
});
it("requires disposable SQL consent and clears observations on edit",async()=>{
 location.hash="#/mysql-lab";
 const fetcher=vi.fn(async(url:string)=>new Response(JSON.stringify(url.endsWith("/mysql-playground/status")?{enabled:true}:url.endsWith("/mysql-playground/run")?{success:true,timedOut:false,truncated:false,output:"quantity\\n5"}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const input=await screen.findByRole("textbox",{name:"자유 SQL 스크립트"});const run=screen.getByRole("button",{name:"새 환경에서 SQL 실행"});
 expect(run).toBeDisabled();fireEvent.click(screen.getByRole("checkbox",{name:/폐기되는 새 MySQL/}));
 await waitFor(()=>expect(run).toBeEnabled());fireEvent.click(run);expect(await screen.findByText("실행 성공")).toBeInTheDocument();
 fireEvent.change(input,{target:{value:"SELECT 1;"}});
 expect(screen.queryByText("실행 성공")).not.toBeInTheDocument();
});

it("calculates a prerequisite path only on click and exposes linked evidence",async()=>{
 location.hash="#/adaptive-path";
 const t={id:"s-ioc",domain:"SPRING",title:"IoC 목표",status:"UNOBSERVED",priority:3};
 const step={...t,distance:0,why:"학습 이유",application:"실무",aiEra:"AI 검증",href:"#/spring/ioc",next:{label:"개념 학습",href:"#/spring/ioc",reason:"미평가"},requiredBy:[],prerequisites:[],modes:[],sources:[{id:"S62-DI",title:"생성자 주입",version:"Spring 6.2",evidence:"생성자 근거",practice:"실습",url:"https://docs.spring.io/"}],sourceUrl:"https://docs.spring.io/"};
 const fetcher=vi.fn(async(url:string)=>new Response(JSON.stringify(url.endsWith("/adaptive-path")?{targets:[t],recommended:[t],edgeCount:1,asOf:"2026-12-05T12:00:00"}:url.includes("/adaptive-path/s-ioc?")?{asOf:"2026-12-05T12:00:00",target:"s-ioc",depth:4,discovered:1,steps:[step],skipped:[],beyondDepth:[]}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const calculate=await screen.findByRole("button",{name:"학습 경로 계산"});
 expect(fetcher.mock.calls.filter(([url])=>url.includes("/adaptive-path/s-ioc?"))).toHaveLength(0);
 fireEvent.click(calculate);
 expect(await screen.findByText("나에게 필요한 학습 순서")).toBeInTheDocument();
 expect(screen.getByRole("link",{name:"개념 학습 →"})).toHaveAttribute("href","#/spring/ioc");
 expect(screen.getByText("관련 공식 근거 1개 (AI 호출 없음)")).toBeInTheDocument();
});

it("requires separate embedding consent and leaves semantic candidates outside AI generation",async()=>{
 location.hash="#/grounded";
 const card={id:"J21-VTHREAD",domain:"JAVA",version:"Java 21",title:"가상 스레드 근거",url:"https://docs.oracle.com/",evidence:"모의 벡터로 찾은 근거",practice:"직접 실습",checkedOn:"2026-12-05"};
 const fetcher=vi.fn(async(url:string,options?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/grounded/hybrid/status")?{enabled:true}:url.endsWith("/grounded/status")?{enabled:true}:url.endsWith("/grounded/hybrid/search")?{status:"CANDIDATES",method:"HYBRID",matches:[{card,similarity:.81,keyword:false}],notice:"의미 후보"}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const input=await screen.findByRole("textbox",{name:"공부하고 싶은 질문"});
 fireEvent.change(input,{target:{value:"다른 표현으로 질문"}});
 const btn=screen.getByRole("button",{name:"혼합 의미 검색"});expect(btn).toBeDisabled();
 fireEvent.click(screen.getByRole("checkbox",{name:/의미 검색을 위해 로컬/}));
 await waitFor(()=>expect(btn).toBeEnabled());fireEvent.click(btn);
 expect(await screen.findByText("가상 스레드 근거")).toBeInTheDocument();
 expect(screen.queryByRole("button",{name:"근거 기반 설명 요청"})).not.toBeInTheDocument();
 expect(fetcher.mock.calls.filter(([url])=>url.endsWith("/grounded/explain"))).toHaveLength(0);
 fireEvent.change(input,{target:{value:"다른 질문"}});expect(screen.queryByText("가상 스레드 근거")).not.toBeInTheDocument();
});

it("keeps retention reference hidden until the written answer is submitted",async()=>{
 location.hash="#/retention";
 const item={position:0,cardId:"x",nodeId:"s-ioc",domain:"SPRING",title:"IoC",kind:"RECALL",prompt:"설명해 보세요",answer:null,reference:null,rubric:null,rating:null};
 const fetcher=vi.fn(async(url:string,opts?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/retention/history")?[]:url.endsWith("/retention")?{total:98,due:0,fresh:98,attempts:0,cards:[]}:url.endsWith("/retention/sessions")?{id:"test",status:"OPEN",items:[item]}:url.endsWith("/answer")?{id:"test",status:"OPEN",items:[{...item,answer:"내 답",reference:"참고 설명",rubric:"핵심 확인"}]}:url.endsWith("/rate")?{id:"test",status:"DONE",items:[{...item,answer:"내 답",reference:"참고 설명",rubric:"핵심 확인",rating:"GOOD"}]}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 fireEvent.click(await screen.findByRole("button",{name:"인출 시험 시작"}));
 const answer=await screen.findByRole("textbox",{name:"자료 없이 답안 작성"});expect(screen.queryByText("참고 설명")).not.toBeInTheDocument();
 fireEvent.change(answer,{target:{value:"내 답"}});fireEvent.click(screen.getByRole("button",{name:"답안 제출 후 해설 보기"}));
 expect(await screen.findByText("참고 설명")).toBeInTheDocument();fireEvent.click(screen.getByRole("button",{name:"자료 없이 설명 가능"}));expect(await screen.findByRole("heading",{name:"시험 완료"})).toBeInTheDocument();
});

it("blank coding begins empty and only sends authored source on submit",async()=>{
 location.hash="#/blank-exam";const fetcher=vi.fn(async(url:string,opts?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/blank-exam")?{enabled:true,tasks:[{id:"stock",title:"백지 재고",nodeId:"deep-invariants",description:"전체 클래스 작성",sampleInput:"5",sampleOutput:"5",total:5}]}:url.endsWith("/submit")?{id:"a",passed:5,total:5,feedback:"통과"}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const editor=await screen.findByRole("textbox",{name:"백지 코드"});expect(editor).toHaveValue("");
 const btn=screen.getByRole("button",{name:"전체 시험 제출"});expect(btn).toBeDisabled();fireEvent.change(editor,{target:{value:"public class Main {}"}});fireEvent.click(btn);
 expect(await screen.findByText(/5\/5 통과/)).toBeInTheDocument();
 const req=fetcher.mock.calls.find(([u])=>u.endsWith("/submit"));expect(JSON.parse(String(req?.[1]?.body)).code).toBe("public class Main {}");
});

it("shows project contract learning guide without running local commands",async()=>{
 location.hash="#/project-lab";mockApi();render(<App/>);
 expect(await screen.findByRole("heading",{name:"실무 프로젝트 검증 · Commerce API"})).toBeInTheDocument();
 expect(screen.getByText("모의 결제와 트랜잭션 실패")).toBeInTheDocument();
 expect(screen.getByLabelText("프로젝트 검증 JSON")).toBeInTheDocument();
});

it("expert planning is explicit and does not start a model call",async()=>{location.hash="#/experts";mockApi();render(<App/>);expect(await screen.findByRole("heading",{name:"전문가 협력 학습실"})).toBeInTheDocument();expect(screen.getByRole("button",{name:"AI 없이 근거 및 회의 계획 확인"})).toBeDisabled();expect(screen.queryByRole("button",{name:"전문가 회의 실행"})).not.toBeInTheDocument();});

it("adaptive interview hides references until both answers are submitted",async()=>{
 location.hash="#/interview";const item={id:"i",caseId:"deep-numbers",nodeId:"deep-numbers",domain:"JAVA",title:"정수 범위",status:"QUESTION",question:"첫 질문",answer:null,followup:null,followupAnswer:null,reference:null,sources:[]};
 const fetcher=vi.fn(async(url:string,opts?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/adaptive-interviews/ai-status")?{localReady:true,cloudReady:false,remaining:3}:url.endsWith("/ai-review")?{status:"NONE",model:null,stages:[],notice:"선택형"}:url.endsWith("/adaptive-interviews")?opts?.method==="POST"?item:{options:[],history:[],notice:"추천"}:url.endsWith("/answer")?{...item,status:"FOLLOWUP",answer:"첫 답",followup:"꼬리 질문"}:url.endsWith("/followup")?{...item,status:"REVIEW",answer:"첫 답",followup:"꼬리 질문",followupAnswer:"두 번째 답",reference:"숨겨진 참고 답안",followupReference:"꼬리 해설"}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);fireEvent.click(await screen.findByRole("button",{name:"기술 면접 시작"}));
 fireEvent.change(await screen.findByRole("textbox",{name:"면접 답변"}),{target:{value:"첫 답"}});fireEvent.click(screen.getByRole("button",{name:"답변 제출 · 꼬리 질문"}));
 const follow=await screen.findByRole("textbox",{name:"꼬리 질문 답변"});expect(screen.queryByText("숨겨진 참고 답안")).not.toBeInTheDocument();fireEvent.change(follow,{target:{value:"두 번째 답"}});fireEvent.click(screen.getByRole("button",{name:"꼬리 답변 제출 · 해설"}));expect(await screen.findByText("숨겨진 참고 답안")).toBeInTheDocument();expect(await screen.findByRole("button",{name:"AI 면접 답변 검토"})).toBeDisabled();
});

it("home offers a model-free daily study plan and requires backup consent",async()=>{location.hash="#/home";mockApi();render(<App/>);expect(await screen.findByRole("button",{name:"오늘의 계획 만들기"})).toBeEnabled();fireEvent.click(screen.getByText("학습 기록 백업"));expect(screen.getByRole("button",{name:"학습 DB 백업"})).toBeDisabled();});

it("groups all learning navigation and preserves current route",async()=>{location.hash="#/home";mockApi();render(<App/>);const nav=screen.getByRole("navigation",{name:"주 메뉴"});expect(nav.querySelectorAll(".nav-group")).toHaveLength(5);expect(nav.querySelectorAll('a[href^="#/"]')).toHaveLength(24);expect(nav.querySelector('a[href="#/locker-lab"]')).toHaveTextContent("JUnit · 보관함 실습");expect(nav.querySelector('a[href="#/execution-trace"]')).toHaveTextContent("코드 실행 흐름");expect(nav.querySelector('[aria-current="page"]')).toHaveTextContent("오늘의 학습");});

it("keeps three Spring file drafts and sends all authored files only on explicit run",async()=>{location.hash="#/spring-project";const challenge={id:"reservation-api",revision:"spring-project-v1",title:"재고 예약",description:"세 파일",requirements:["요구"],contracts:["계약"],why:"이유",aiEra:"검증",hints:["힌트"],reflection:["설명"],sourceUrls:[],files:[{name:"ReservationController.java",code:"controller"},{name:"ReservationService.java",code:"service"},{name:"ProductRepository.java",code:"repository"}],publicTests:4,fullTests:10};const fetcher=vi.fn(async(url:string,opts?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/spring-project/run")?{id:null,status:"FAIL",passed:2,total:4,saved:false,feedback:"다시 확인"}:url.endsWith("/spring-project")?{enabled:true,challenge,history:[]}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));vi.stubGlobal("fetch",fetcher);render(<App/>);const first=await screen.findByRole("textbox",{name:"ReservationController.java 코드"});fireEvent.change(first,{target:{value:"my controller"}});fireEvent.click(screen.getByRole("button",{name:"ReservationService.java"}));fireEvent.change(screen.getByRole("textbox",{name:"ReservationService.java 코드"}),{target:{value:"my service"}});fireEvent.click(screen.getByRole("button",{name:"ReservationController.java"}));expect(screen.getByRole("textbox",{name:"ReservationController.java 코드"})).toHaveValue("my controller");expect(fetcher.mock.calls.filter(([u])=>u.endsWith("/run"))).toHaveLength(0);fireEvent.click(screen.getByRole("button",{name:"공개 계약 실행 (4)"}));expect(await screen.findByText("2/4 통과")).toBeInTheDocument();const req=fetcher.mock.calls.find(([u])=>u.endsWith("/spring-project/run"));expect(JSON.parse(String(req?.[1]?.body))).toEqual({revision:"spring-project-v1",mode:"PUBLIC",challengeId:"reservation-api",engine:"H2",files:{"ReservationController.java":"my controller","ReservationService.java":"my service","ProductRepository.java":"repository"}});});

it("independent Spring transfer exam hides hints and only submits to chosen engine",async()=>{location.hash="#/spring-project/seat-cancellation/MYSQL";const challenge={id:"seat-cancellation",revision:"seat-v1",title:"좌석 취소",description:"응용",requirements:["취소"],contracts:[],why:"상태",aiEra:"검증",hints:[],reflection:[],sourceUrls:[],files:[{name:"ReservationController.java",code:"controller"},{name:"ReservationService.java",code:"service"},{name:"ProductRepository.java",code:"repository"}],publicTests:4,fullTests:10};const fetcher=vi.fn(async(url:string,opts?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/spring-project/run")?{id:"attempt",status:"FAIL",passed:7,total:10,saved:true,engine:"MYSQL",feedback:"확인",cases:[{id:"cancel",label:"동시 취소",status:"FAIL",hint:"복원 한 번"}]}:url.includes("/spring-project?")?{enabled:true,challenge,history:[]}:url.endsWith("/spring-project/history")?[]:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));vi.stubGlobal("fetch",fetcher);render(<App/>);expect(await screen.findByRole("textbox",{name:"ReservationController.java 코드"})).toBeEnabled();expect(screen.getByLabelText("실행 DB")).toHaveValue("MYSQL");expect(screen.queryByText("단계별 힌트")).not.toBeInTheDocument();expect(screen.queryByRole("button",{name:"공개 계약 실행 (4)"})).not.toBeInTheDocument();fireEvent.click(screen.getByRole("button",{name:"전체 계약 제출 (10)"}));expect(await screen.findByText("동시 취소")).toBeInTheDocument();expect(screen.queryByRole("button",{name:"저장된 제출 AI 검토"})).not.toBeInTheDocument();expect(JSON.parse(String(fetcher.mock.calls.find(([u])=>u.endsWith("/spring-project/run"))?.[1]?.body)).engine).toBe("MYSQL");});

it("Java depth requires an attempted response before revealing a worked explanation",async()=>{location.hash="#/books/string-value";mockApi();render(<App/>);expect(await screen.findByRole("heading",{name:"동작 원리부터 새로운 요구사항까지"})).toBeInTheDocument();const input=screen.getAllByLabelText("내 답변 (임시)")[0];const button=screen.getAllByRole("button",{name:"내 답변과 참고 설명 비교"})[0];expect(button).toBeDisabled();expect(screen.queryByText("new는 별도 객체를 만들고 참조 동일성이 다르다.")).not.toBeInTheDocument();fireEvent.change(input,{target:{value:"두 객체가 다르다"}});fireEvent.click(button);expect(screen.getByText("new는 별도 객체를 만들고 참조 동일성이 다르다.")).toBeInTheDocument();});

it("Spring depth questions connect to a registered experiment and require a written response",async()=>{location.hash="#/spring/transaction";const unit={id:"transaction",title:"트랜잭션",whyLearn:"필요",whyUse:"대안",mechanism:"원리",code:"@Transactional",application:"실무",aiEra:"AI",pitfall:"주의",prompt:"예측",options:["1","2"],exercise:"롤백 확인",verify:"RollbackLabTest",sourceUrl:"https://docs.spring.io/",revision:"1",read:false,latest:null};vi.stubGlobal("fetch",vi.fn(async(url:string)=>new Response(JSON.stringify(url.endsWith("/spring-course")?[unit]:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[]))));render(<App/>);expect(await screen.findByRole("heading",{name:"실무 판단과 반례 검증"})).toBeInTheDocument();expect(screen.getByText(/기존 Spring 실습: RollbackLabTest/)).toBeInTheDocument();const btn=screen.getAllByRole("button",{name:"내 답변과 참고 설명 비교"})[0];expect(btn).toBeDisabled();fireEvent.change(screen.getAllByLabelText("내 답변 (임시)")[0],{target:{value:"롤백 가능"}});fireEvent.click(btn);expect(screen.getByText("flush 후에도 동일 트랜잭션이 롤백되면 커밋되지 않는다.")).toBeInTheDocument();});


it("runs fixed evidence experiments only on demand and clears stale observations",async()=>{
 location.hash="#/grounded";
 const card={id:"J21-STREAM",domain:"JAVA",version:"Java 21",title:"스트림 실험 근거",url:"https://docs.oracle.com/",evidence:"지연 실행",practice:"고정 입력",checkedOn:"2026-12-05"};
 const fetcher=vi.fn(async(url:string,options?:RequestInit)=>new Response(JSON.stringify(
 url.endsWith("/grounded/experiments")?["J21-STREAM"]:
 url.endsWith("/grounded/experiment/J21-STREAM")?{sourceId:card.id,javaVersion:21,status:"PASS",expected:"before=0",actual:"before=0",limits:"고정 입력만"}:
 url.endsWith("/grounded/status")?{enabled:false}:
 url.includes("/grounded/search?")?{corpusVersion:"grounded-v4",status:"MATCH",sources:[card],notice:"검색 결과"}:
 url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const input=await screen.findByRole("textbox",{name:"공부하고 싶은 질문"});
 fireEvent.change(input,{target:{value:"stream"}});
 fireEvent.click(screen.getByRole("button",{name:"공식 근거 검색"}));
 const button=await screen.findByRole("button",{name:"실제 동작 검증"});
 expect(fetcher.mock.calls.filter(([url])=>url.includes("/grounded/experiment/"))).toHaveLength(0);
 fireEvent.click(button);
 expect(await screen.findByText("Java 21 · 예상과 일치")).toBeInTheDocument();
 expect(screen.getByText("관찰: before=0")).toBeInTheDocument();
 expect(screen.getByText("범위: 고정 입력만")).toBeInTheDocument();
 expect(fetcher.mock.calls.filter(([url])=>url.endsWith("/grounded/experiment/J21-STREAM"))[0][1]?.method).toBe("POST");
 expect(fetcher.mock.calls.filter(([url])=>/\/grounded\/(explain|check-claims|hybrid\/search)$/.test(url))).toHaveLength(0);
 fireEvent.change(input,{target:{value:"optional"}});
 expect(screen.queryByText("관찰: before=0")).not.toBeInTheDocument();
});


it("keeps an AI claim unverified even after its associated Spring experiment matches",async()=>{
 location.hash="#/grounded";
 const card={id:"S62-TX",domain:"SPRING",version:"Spring 6.2",title:"롤백 실험 근거",url:"https://docs.spring.io/",evidence:"런타임 예외와 검사 예외는 기본 롤백 규칙이 다릅니다.",practice:"예외 주입",checkedOn:"2026-12-05"};
 const reply={model:"mock",answer:{status:"ANSWERED",claims:[{text:"AI의 설명은 별도 판단 대상입니다.",sourceId:card.id,support:card.evidence}],whyLearn:"이유",practice:"검증 제안",limits:"한계"},sources:[card],verificationNotice:"근거 연결만 확인"};
 const fetcher=vi.fn(async(url:string)=>new Response(JSON.stringify(
 url.endsWith("/grounded/experiments")?[card.id]:
 url.endsWith("/grounded/experiment/S62-TX")?{sourceId:card.id,javaVersion:21,status:"PASS",expected:"runtimeRows=0",actual:"runtimeRows=0",limits:"임시 H2 사례"}:
 url.endsWith("/grounded/status")?{enabled:true}:
 url.endsWith("/grounded/explain")?reply:
 url.includes("/grounded/search?")?{corpusVersion:"grounded-v4",status:"MATCH",sources:[card],notice:"검색 결과"}:
 url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const input=await screen.findByRole("textbox",{name:"공부하고 싶은 질문"});
 fireEvent.change(screen.getByLabelText("기술 범위"),{target:{value:"SPRING"}});
 fireEvent.change(input,{target:{value:"트랜잭션 롤백"}});
 fireEvent.click(screen.getByRole("button",{name:"공식 근거 검색"}));
 const consent=await screen.findByRole("checkbox",{name:/질문과 검색된 요약을 로컬/});
 fireEvent.click(consent);
 const explain=screen.getByRole("button",{name:"근거 기반 설명 요청"});
 await waitFor(()=>expect(explain).toBeEnabled());fireEvent.click(explain);
 const button=await screen.findByRole("button",{name:"주장 관련 실험 실행"});
 expect(screen.getByText("검증 상태: AI 해석의 의미적 정확성은 미검증입니다.")).toBeInTheDocument();
 fireEvent.click(button);
 await waitFor(()=>expect(screen.getAllByText("관찰: runtimeRows=0")).toHaveLength(2));
 expect(screen.getByText("검증 상태: AI 해석의 의미적 정확성은 미검증입니다.")).toBeInTheDocument();
 expect(fetcher.mock.calls.filter(([url])=>url.endsWith("/grounded/explain"))).toHaveLength(1);
 expect(fetcher.mock.calls.filter(([url])=>url.endsWith("/grounded/check-claims"))).toHaveLength(0);
});


it("does not present disabled MySQL experiments or confuse infrastructure failure with AI",async()=>{
 location.hash="#/grounded";
 const card={id:"M84-MVCC",domain:"MYSQL",version:"MySQL 8.4",title:"스냅샷 실험 근거",url:"https://dev.mysql.com/doc/refman/8.4/",evidence:"격리 수준별 스냅샷",practice:"두 연결",checkedOn:"2026-12-05"};
 const fetcher=vi.fn(async(url:string)=>new Response(JSON.stringify(
 url.endsWith("/grounded/experiments")?[]:
 url.endsWith("/grounded/status")?{enabled:false}:
 url.includes("/grounded/search?")?{corpusVersion:"grounded-v4",status:"MATCH",sources:[card],notice:"검색 결과"}:
 url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const input=await screen.findByRole("textbox",{name:"공부하고 싶은 질문"});
 fireEvent.change(screen.getByLabelText("기술 범위"),{target:{value:"MYSQL"}});
 fireEvent.change(input,{target:{value:"MVCC"}});
 fireEvent.click(screen.getByRole("button",{name:"공식 근거 검색"}));
 expect(await screen.findByText("스냅샷 실험 근거")).toBeInTheDocument();
 expect(screen.queryByRole("button",{name:"실제 동작 검증"})).not.toBeInTheDocument();
 expect(screen.getByText(/GROUNDED_MYSQL_ENABLED=true/)).toBeInTheDocument();
 expect(fetcher.mock.calls.filter(([url])=>url.includes("/grounded/experiment/"))).toHaveLength(0);
});
it("displays observed MySQL results and keeps a failed rerun from displaying a stale pass",async()=>{
 location.hash="#/grounded";
 const card={id:"M84-MVCC",domain:"MYSQL",version:"MySQL 8.4",title:"스냅샷 실험 근거",url:"https://dev.mysql.com/doc/refman/8.4/",evidence:"격리 수준별 스냅샷",practice:"두 연결",checkedOn:"2026-12-05"};
 let attempts=0;
 const fetcher=vi.fn(async(url:string)=>{
 if(url.endsWith("/grounded/experiment/M84-MVCC")){
  if(++attempts>1)return new Response("",{status:503});
  return new Response(JSON.stringify({sourceId:card.id,javaVersion:21,status:"PASS",expected:"RR=5,5; RC=4,2",actual:"RR=5,5; RC=4,2",limits:"MySQL 8.4.6 / 격리 InnoDB"}));
 }
 return new Response(JSON.stringify(url.endsWith("/grounded/experiments")?[card.id]:url.endsWith("/grounded/status")?{enabled:false}:url.includes("/grounded/search?")?{corpusVersion:"grounded-v4",status:"MATCH",sources:[card],notice:"검색 결과"}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[]));
 });
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const input=await screen.findByRole("textbox",{name:"공부하고 싶은 질문"});
 fireEvent.change(screen.getByLabelText("기술 범위"),{target:{value:"MYSQL"}});
 fireEvent.change(input,{target:{value:"MVCC"}});
 fireEvent.click(screen.getByRole("button",{name:"공식 근거 검색"}));
 const btn=await screen.findByRole("button",{name:"실제 동작 검증"});fireEvent.click(btn);
 expect(await screen.findByText("MySQL 실행 · 예상과 일치")).toBeInTheDocument();
 expect(screen.getByText("관찰: RR=5,5; RC=4,2")).toBeInTheDocument();
 fireEvent.click(btn);
 expect(await screen.findByRole("alert")).toHaveTextContent("GROUNDED_MYSQL_ENABLED");
 expect(screen.queryByText("MySQL 실행 · 예상과 일치")).not.toBeInTheDocument();
 expect(fetcher.mock.calls.filter(([url])=>/\/grounded\/(explain|check-claims|hybrid\/search)$/.test(url))).toHaveLength(0);
});


it("grades editorial counterexamples only after a learner submits and never calls AI",async()=>{
 location.hash="#/grounded";
 const question={id:"ce-test",sourceId:"J21-JMM",title:"원자성 반례",claim:"volatile이면 복합 연산도 원자적이다.",evidence:"복합 연산은 별도 원자성 보장이 필요하다."};
 const fetcher=vi.fn(async(url:string,options?:RequestInit)=>new Response(JSON.stringify(
 url.endsWith("/grounded/counterexamples/grade")?{id:question.id,correct:false,expected:"CONTRADICTED",reason:"복합 연산을 구분해야 합니다.",sourceUrl:"https://docs.oracle.com/",practice:"카운터 비교"}:
 url.includes("/grounded/counterexamples?")?[question]:
 url.endsWith("/grounded/status")?{enabled:false}:
 url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 fireEvent.click(await screen.findByRole("button",{name:"반례 연습 시작"}));
 expect(await screen.findByText(question.claim,{exact:false})).toBeInTheDocument();
 expect(screen.queryByText("복합 연산을 구분해야 합니다.")).not.toBeInTheDocument();
 const submit=screen.getByRole("button",{name:"판단 제출"});
 expect(submit).toBeDisabled();
 fireEvent.click(screen.getByRole("radio",{name:"근거에 부합"}));fireEvent.click(submit);
 expect(await screen.findByText("오답 · 근거와 모순")).toBeInTheDocument();
 expect(screen.getByText("반례 연습 완료: 0/1")).toBeInTheDocument();
 expect(submit).toBeDisabled();
 const gradeCalls=fetcher.mock.calls.filter(([url])=>url.endsWith("/grounded/counterexamples/grade"));
 expect(gradeCalls).toHaveLength(1);
 expect(JSON.parse(String(gradeCalls[0][1]?.body))).toEqual({id:question.id,verdict:"SUPPORTED_BY_SUMMARY"});
 expect(fetcher.mock.calls.filter(([url])=>/\/grounded\/(explain|check-claims|hybrid\/search)$/.test(url))).toHaveLength(0);
 fireEvent.change(screen.getByLabelText("기술 범위"),{target:{value:"SPRING"}});
 expect(screen.queryByText("오답 · 근거와 모순")).not.toBeInTheDocument();
});


it("requires a transfer prediction and links to the matching RAG question without automatic AI",async()=>{
 location.hash="#/books/string-value";mockApi();render(<App/>);
 expect(await screen.findByRole("heading",{name:"실무 적용 미니 사례"})).toBeInTheDocument();
 const input=screen.getByLabelText("예상 결과와 검증 방법 (임시)");
 const button=screen.getByRole("button",{name:"예측과 검증 기준 비교"});
 expect(button).toBeDisabled();
 expect(screen.queryByRole("heading",{name:"기대 결과"})).not.toBeInTheDocument();
 fireEvent.change(input,{target:{value:"PAID만 승인 경로로 처리하고 파싱된 상태로 테스트한다."}});
 fireEvent.click(button);
 expect(screen.getByRole("heading",{name:"기대 결과"})).toBeInTheDocument();
 expect(screen.getByRole("heading",{name:"검증 기준"})).toBeInTheDocument();
 fireEvent.change(input,{target:{value:"수정한 예상"}});
 expect(screen.queryByRole("heading",{name:"기대 결과"})).not.toBeInTheDocument();
 const link=screen.getByRole("link",{name:/관련 공식 근거·실험 검색 준비/});
 expect(link.getAttribute("href")).toBe("#/grounded/JAVA/"+encodeURIComponent("문자열 비교"));
});


it("previews a long-term curriculum only on request and selects the first prerequisite without saving a plan",async()=>{
 location.hash="#/home";
 const target={id:"string-value",title:"문자열",domain:"JAVA",status:"UNOBSERVED"};
 const activity={kind:"CONCEPT",nodeId:target.id,title:target.title,href:"#/books/string-value",minutes:60,reason:"기초부터"};
 const roadmap={asOf:"2026-12-07",targetId:target.id,targetTitle:target.title,days:14,dailyMinutes:60,totalNodes:2,scheduledNodes:1,scheduledReviewRecords:0,remainingReviewRecords:1,remainingNodes:[{id:"later",title:"미배치 단원",status:"UNOBSERVED"}],calendar:[{date:"2026-12-07",nodeId:target.id,plannedMinutes:60,activities:[activity]}],notice:"예상 계획"};
 const dashboard={day:"2026-12-07",plan:null,marks:[],targets:[target],dueReviews:0,focusStats:{completedToday:0,plannedFocusMinutesToday:0,completedLast7Days:0,plannedFocusMinutesLast7Days:0},focusSession:null,budgets:[],activity:[],notice:"자기 기록"};
 const fetcher=vi.fn(async(url:string,options?:RequestInit)=>new Response(JSON.stringify(url.includes("/long-term-curriculum?")?roadmap:url.endsWith("/daily-learning")?dashboard:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 fireEvent.click(await screen.findByText("장기 계획 및 이력"));
 const btn=await screen.findByRole("button",{name:"장기 계획 계산 / 갱신"});
 expect(fetcher.mock.calls.filter(([url])=>url.includes("/long-term-curriculum?"))).toHaveLength(0);
 fireEvent.click(btn);
 expect(await screen.findByText(/단원 배치 1\/2/)).toBeInTheDocument();
 fireEvent.click(screen.getByRole("button",{name:"첫 단원을 오늘의 목표로 선택"}));
 expect(screen.getByLabelText("학습 목표")).toHaveValue("string-value");
 expect(fetcher.mock.calls.filter(([url,options])=>url.endsWith("/daily-learning")&&options?.method==="POST")).toHaveLength(0);
 expect(fetcher.mock.calls.filter(([url])=>/\/grounded\/(explain|check-claims)/.test(url))).toHaveLength(0);
 fireEvent.change(screen.getByLabelText("장기 학습 기간"),{target:{value:"7"}});
 expect(screen.queryByText(/단원 배치 1\/2/)).not.toBeInTheDocument();
});


it("keeps curriculum history writes explicit and displays no-data learning comparisons",async()=>{
 location.hash="#/home";
 const day="2026-12-07";
 const dashboard={day,plan:null,marks:[],targets:[{id:"string-value",title:"문자열",domain:"JAVA",status:"UNOBSERVED"}],dueReviews:0,focusStats:{completedToday:0,plannedFocusMinutesToday:0,completedLast7Days:0,plannedFocusMinutesLast7Days:0},focusSession:null,budgets:[],activity:[],notice:"자기 기록"};
 const plan={asOf:day,targetId:"string-value",targetTitle:"문자열",days:7,dailyMinutes:60,totalNodes:1,scheduledNodes:1,scheduledReviewRecords:0,remainingReviewRecords:0,deferredNodes:[],remainingNodes:[],calendar:[{date:day,nodeId:"string-value",plannedMinutes:60,activities:[]}],notice:"예상"};
 const saved={id:"plan-a",goalId:"goal-a",version:1,latest:true,skipObserved:false,plan,markedDays:[],elapsedDays:0,unmarkedPastDays:0,notice:"자기 표시"};
 const report={previousStart:"2026-11-24",previousEnd:"2026-11-30",recentStart:"2026-12-01",recentEnd:day,days:7,modes:[{mode:"JAVA_CODING",previousAttempts:0,recentAttempts:1,previousItems:0,recentItems:1,pairedItems:0,beforePass:0,afterPass:0,improved:0,regressed:0,changePercentagePoints:null}],firstExams:[],notice:"공통 문항만 비교"};
 const fetcher=vi.fn(async(url:string,options?:RequestInit)=>new Response(JSON.stringify(
  url.includes("/learning-outcomes?")?report:
  url.includes("/long-term-curriculum?")?plan:
  url.endsWith("/curriculum-history/plan-a/days/"+day)?{...saved,markedDays:[day]}:
  url.endsWith("/curriculum-history/plan-a")?saved:
  url.endsWith("/curriculum-history")?options?.method==="POST"?saved:[{id:saved.id,goalId:saved.goalId,version:1,targetId:plan.targetId,createdAt:day+"T00:00:00"}]:
  url.endsWith("/daily-learning")?dashboard:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 fireEvent.click(await screen.findByText("장기 계획 및 이력"));
 fireEvent.click(await screen.findByRole("button",{name:"장기 계획 계산 / 갱신"}));
 const save=await screen.findByRole("button",{name:"현재 기록으로 장기 목표 저장"});
 expect(fetcher.mock.calls.filter(([url,opts])=>url.endsWith("/curriculum-history")&&opts?.method==="POST")).toHaveLength(0);
 fireEvent.click(save);
 expect(await screen.findByText(/장기 계획 저장 완료/)).toBeInTheDocument();
 fireEvent.click(screen.getByRole("button",{name:"저장된 계획 조회"}));
 fireEvent.change(await screen.findByLabelText("계획 버전 선택"),{target:{value:"plan-a"}});
 const mark=await screen.findByLabelText("이 날짜의 계획 활동을 수행했다고 직접 표시");
 fireEvent.click(mark);
 expect(await screen.findByText(/활동 표시 1\/7일/)).toBeInTheDocument();
 fireEvent.click(screen.getByText("학습 성과 및 근거 분석"));
 fireEvent.click(screen.getByRole("button",{name:"성과 비교 조회"}));
 expect(await screen.findByText("공통 문항 없음 · 변화 미측정")).toBeInTheDocument();
 expect(screen.getByText("아직 첫 시험 기록이 없습니다.")).toBeInTheDocument();
 expect(fetcher.mock.calls.filter(([url,opts])=>url.includes("/curriculum-history/plan-a/days/")&&opts?.method==="PUT")).toHaveLength(1);
});


it("displays delayed recall and assistance evidence without inventing missing results",async()=>{
 location.hash="#/home";
 const day="2026-12-07";
 const dashboard={day,plan:null,marks:[],targets:[],dueReviews:0,focusStats:{completedToday:0,plannedFocusMinutesToday:0,completedLast7Days:0,plannedFocusMinutesLast7Days:0},focusSession:null,budgets:[],activity:[],notice:"자기 기록"};
 const report={start:"2026-11-10",end:day,delayedRecall:[{band:"24H_TO_7D",cards:1,good:0,goodPercent:0},{band:"30D_PLUS",cards:0,good:0,goodPercent:null}],mistakes:[{questionId:1,prompt:"반복 실수",currentCause:"CONCEPT",incorrect:2,attempts:3}],assistance:[{kind:"NO_AI_REPORTED",firstAttempts:1,passed:1,timedAttempts:1,reportedMinutes:15,timedPassed:1}],notice:"자기 기록이며 인과 효과는 아닙니다."};
 const fetcher=vi.fn(async(url:string)=>new Response(JSON.stringify(url.includes("/learning-evidence?")?report:url.endsWith("/daily-learning")?dashboard:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 fireEvent.click(await screen.findByText("학습 성과 및 근거 분석"));
 const btn=await screen.findByRole("button",{name:"학습 근거 분석 조회"});
 expect(fetcher.mock.calls.filter(([url])=>url.includes("/learning-evidence?"))).toHaveLength(0);
 fireEvent.click(btn);
 expect(await screen.findByText(/24시간 이상 ~ 7일 미만 · 0\/1 GOOD/)).toBeInTheDocument();
 expect(screen.getByText(/30일 이상 · 관찰 없음 · 미측정/)).toBeInTheDocument();
 expect(screen.getByRole("link",{name:"반복 실수"})).toBeInTheDocument();
 expect(screen.getByText(/합계 15분/)).toBeInTheDocument();
 fireEvent.change(screen.getByLabelText("심화 분석 기간"),{target:{value:"7"}});
 expect(screen.queryByText(/합계 15분/)).not.toBeInTheDocument();
});
it("sends structured review only after consent and keeps model verdict explicitly unverified",async()=>{
 location.hash="#/experts";
 const plan={sources:[{id:"J21-JMM",title:"volatile",evidence:"복합 연산은 원자적이지 않다.",url:"https://docs.oracle.com/",practice:"반례",version:"Java 21"}],roles:["JAVA_EXPERT","REVIEW_COACH"],missing:[],steps:[],maxCalls:2,remaining:9,notice:"계획"};
 const reply={status:"MODEL_REVIEW",plan,stages:[],attemptedCalls:2,maxOutputTokens:3000,notice:"모델 설명은 미검증",findings:[{role:"JAVA_EXPERT",quote:"복합 연산이 원자적이다.",sourceId:"J21-JMM",evidenceQuote:"복합 연산은 원자적이지 않다.",verdict:"CONTRADICTED",reason:"모순"}]};
 const fetcher=vi.fn(async(url:string,options?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/experts/status")?{localReady:true,cloudReady:false,remaining:9,dailyLimit:9}:url.endsWith("/experts/plan")?plan:url.endsWith("/experts/run")?reply:url.endsWith("/adaptive-path")?{targets:[]}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 fireEvent.change(await screen.findByLabelText("학습 질문"),{target:{value:"volatile"}});
 fireEvent.change(screen.getByLabelText("첫 번째 분야 검색어"),{target:{value:"volatile"}});
 fireEvent.click(screen.getByRole("checkbox",{name:"복합 설계·오류 검토가 필요함"}));
 fireEvent.click(screen.getByRole("button",{name:"AI 없이 근거 및 회의 계획 확인"}));
 const run=await screen.findByRole("button",{name:"전문가 회의 실행"});
 expect(run).toBeDisabled();
 expect(fetcher.mock.calls.filter(([url])=>url.endsWith("/experts/run"))).toHaveLength(0);
 fireEvent.click(screen.getByRole("checkbox",{name:"질문·근거를 로컬 모델에 전송하는 데 동의"}));
 fireEvent.click(run);
 expect(await screen.findByText("JAVA_EXPERT · 요약과 모순")).toBeInTheDocument();
 expect(screen.getByText(/의미적 판정과 수정안은 미검증/)).toBeInTheDocument();
 const calls=fetcher.mock.calls.filter(([url])=>url.endsWith("/experts/run"));
 expect(calls).toHaveLength(1);expect(JSON.parse(String(calls[0][1]?.body)).structuredReview).toBe(true);
});


it("never starts activity measurement until explicit consent and target selection",async()=>{
 location.hash="#/home";
 const dashboard={day:"2026-12-07",plan:null,marks:[],targets:[],dueReviews:0,focusStats:{completedToday:0,plannedFocusMinutesToday:0,completedLast7Days:0,plannedFocusMinutesLast7Days:0},focusSession:null,budgets:[],activity:[],notice:"기록"};
 const fetcher=vi.fn(async(url:string,opts?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/study-activity")&&opts?.method==="POST"?{id:"test-session",nodeId:"deep-numbers"}:url.endsWith("/adaptive-path")?{targets:[{id:"deep-numbers",title:"수치 연산"}]}:url.endsWith("/daily-learning")?dashboard:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 expect(fetcher.mock.calls.filter(([u])=>u.includes("/study-activity"))).toHaveLength(0);
 const button=await screen.findByText("동의하고 활동 시간 측정 시작");expect(button).toBeDisabled();
 fireEvent.click(screen.getByText("측정 목표 불러오기"));
 fireEvent.change(await screen.findByLabelText("시간 측정 목표"),{target:{value:"deep-numbers"}});
 fireEvent.click(button);
 const stop=await screen.findByRole("button",{name:"활동 시간 측정 종료"});
 fireEvent.click(stop);
 await waitFor(()=>expect(fetcher.mock.calls.filter(([u,o])=>u.endsWith("/study-activity/test-session")&&o?.method==="DELETE")).toHaveLength(1));
 expect(fetcher.mock.calls.filter(([u,o])=>u.endsWith("/study-activity")&&o?.method==="POST")).toHaveLength(1);
});
it("displays delayed examination availability without exposing a future question",async()=>{
 location.hash="#/blank-exam";
 const tasks=[{id:"stock",title:"기초 재고 시험",nodeId:"deep-invariants",description:"Main 작성",sampleInput:"5",sampleOutput:"5",total:5}];
 const rows=[{id:"future",baselineId:"stock",delayDays:30,dueAt:"2027-01-06T12:00:00",state:"WAITING",baseline:{passed:5,total:5,assistance:"UNKNOWN",createdAt:"2026-12-07"},firstAttempt:null,question:null}];
 const fetcher=vi.fn(async(url:string)=>new Response(JSON.stringify(url.endsWith("/blank-exam/followups")?rows:url.endsWith("/blank-exam")?{enabled:true,tasks}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 fireEvent.click(await screen.findByRole("button",{name:"후속 시험 일정 조회"}));
 expect(await screen.findByText(/기한 대기/)).toBeInTheDocument();
 expect(screen.queryByLabelText("후속 시험 백지 코드")).not.toBeInTheDocument();
 expect(screen.queryByRole("button",{name:"후속 시험 첫 제출 저장"})).not.toBeInTheDocument();
});

it("continues a daily plan from a lesson and marks only its explicitly selected activity",async()=>{
 location.hash="#/books/string-value";
 const day="2026-12-07";
 const plan={day,targetTitle:"문자열",steps:[{id:"concept",kind:"개념",title:"문자열",href:"#/books/string-value",minutes:20,reason:"값 비교"},{id:"practice",kind:"실습",title:"문자열 실습",href:"#/practice/1",minutes:20,reason:"직접 구현"}]};
 let marked:string[]=[];
 const fetcher=vi.fn(async(url:string,opts?:RequestInit)=>{
  if(url.endsWith("/daily-learning/steps/concept")&&opts?.method==="PUT"){expect(JSON.parse(String(opts.body))).toEqual({done:true,day});marked=["concept"];}
  return new Response(JSON.stringify(url.endsWith("/daily-learning")?{day,plan,marks:marked}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[]));
 });
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const open=await screen.findByRole("button",{name:"오늘의 학습 이어가기"});
 expect(fetcher.mock.calls.filter(([u])=>u.endsWith("/daily-learning"))).toHaveLength(0);
 fireEvent.click(open);
 const mark=await screen.findByRole("button",{name:"현재 계획 활동 완료 표시"});
 expect(fetcher.mock.calls.filter(([u,o])=>u.includes("/daily-learning/steps/")&&o?.method==="PUT")).toHaveLength(0);
 fireEvent.click(mark);
 expect(await screen.findByRole("link",{name:"실습 · 문자열 실습 (20분)"})).toHaveAttribute("href","#/practice/1");
 expect(screen.queryByRole("button",{name:"현재 계획 활동 완료 표시"})).not.toBeInTheDocument();
});

it("requires explicit session start and server evidence instead of a completion checkbox",async()=>{
 location.hash="#/guided-session";
 const step={id:"prediction",title:"Spring 동작 예측",kind:"SPRING",href:"#/spring/transaction",instruction:"예측 제출",remediation:"#/books/deep-checked"};
 const obs={outcome:"UNOBSERVED",eligible:false,mode:"NONE",recordId:null,passed:null,total:null,observedAt:null,detail:"기록 없음"};
 const state={id:"guided-a",revision:"transaction-track-v1",status:"ACTIVE",stepIndex:2,enteredAt:"2026-12-07T10:00:00",steps:[step],current:step,questions:[],observation:obs,events:[],notice:"자기평가 구분"};
 const passed={...obs,outcome:"PREDICTION_PASS",eligible:true,mode:"SPRING_PREDICTION",recordId:"9",passed:1,total:1};
 const fetcher=vi.fn(async(url:string,opts?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/guided-learning/guided-a/submit")?{...state,stepIndex:3,current:null,observation:null,events:[{stepIndex:2,evidence:passed,at:state.enteredAt}]}:url.endsWith("/guided-learning/guided-a")?{...state,observation:passed}:url.endsWith("/guided-learning")?opts?.method==="POST"?state:[]:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const start=await screen.findByRole("button",{name:"통합 세션 시작 / 이어가기"});
 expect(fetcher.mock.calls.filter(([u])=>u.includes("/guided-learning"))).toHaveLength(0);
 fireEvent.click(start);
 const submit=await screen.findByRole("button",{name:"평가 기록 확인 및 단계 반영"});
 expect(submit).toBeDisabled();
 fireEvent.click(screen.getByRole("button",{name:"현재 단계 평가 기록 다시 조회"}));
 await waitFor(()=>expect(submit).toBeEnabled());
 fireEvent.click(submit);
 expect(await screen.findByRole("heading",{name:"진행 중 · 3/8 단계"})).toBeInTheDocument();
 const req=fetcher.mock.calls.find(([u])=>u.endsWith("/guided-learning/guided-a/submit"));
 expect(JSON.parse(String(req?.[1]?.body))).toEqual({stepIndex:2,answers:null,note:null});
});

it("progressive project requires explicit start and blocks mismatched MySQL code",async()=>{
 location.hash="#/progressive-project";
 const stage={id:"V1-MYSQL",title:"V1 · 실제 MySQL 재검증",challengeId:"reservation-api",revision:"spring-project-v1",engine:"MYSQL",total:10,instruction:"동일 코드"};
 const baseline={id:1,stage:0,attemptId:"h2",sourceHash:"aaa",acceptedAt:"2026-12-08T10:00:00",challengeId:"reservation-api",revision:"spring-project-v1",engine:"H2",passed:10,total:10};
 const candidate={attemptId:"mysql",status:"PASS",passed:10,total:10,at:"2026-12-08T10:01:00",sourceHash:"bbb",fullPass:true,sameCode:false};
 const state={id:"progressive-a",revision:"reservation-evolution-v1",status:"ACTIVE",stage:1,checkpoint:1,enteredAt:"2026-12-08T10:00:00",stages:[stage],current:stage,href:"#/spring-project/reservation-api/MYSQL/h2",baseline,candidates:[candidate],replacements:[],events:[baseline],notice:"코드 비교"};
 const fetcher=vi.fn(async(url:string,opts?:RequestInit)=>new Response(JSON.stringify(url.endsWith("/progressive-project")?opts?.method==="POST"?state:[]:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const start=await screen.findByRole("button",{name:"연속 프로젝트 시작 / 이어가기"});
 expect(fetcher.mock.calls.filter(([u])=>u.includes("/progressive-project"))).toHaveLength(0);
 fireEvent.click(start);
 expect(await screen.findByText(/기준 코드 불일치/)).toBeInTheDocument();
 expect(screen.getByRole("button",{name:"이 전체 제출을 단계 근거로 채택"})).toBeDisabled();
 expect(screen.getByRole("link",{name:"현재 구현 학습실 열기 →"})).toHaveAttribute("href",state.href);
 expect(fetcher.mock.calls.filter(([u])=>u.endsWith("/accept"))).toHaveLength(0);
});
it("imports an earlier reservation checkpoint into the evolution editor only after confirmation",async()=>{
 location.hash="#/spring-project/seat-cancellation/H2/previous";
 const challenge={id:"seat-cancellation",revision:"seat-v1",title:"좌석 취소",description:"응용",requirements:["취소"],contracts:[],why:"상태",aiEra:"검증",hints:[],reflection:[],sourceUrls:[],files:[{name:"ReservationController.java",code:"new controller"},{name:"ReservationService.java",code:"new service"},{name:"ProductRepository.java",code:"new repository"}],publicTests:4,fullTests:10};
 const oldFiles={"ReservationController.java":"prior controller","ReservationService.java":"prior service","ProductRepository.java":"prior repository"};
 const fetcher=vi.fn(async(url:string)=>new Response(JSON.stringify(url.endsWith("/spring-project/history/previous")?{challengeId:"reservation-api",revision:"spring-project-v1",files:oldFiles,status:"PASS",passed:10,total:10}:url.includes("/spring-project?")?{enabled:true,challenge,history:[]}:url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[])));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 const editor=await screen.findByRole("textbox",{name:"ReservationController.java 코드"});
 fireEvent.change(editor,{target:{value:"my current draft"}});
 expect(fetcher.mock.calls.filter(([u])=>u.endsWith("/history/previous"))).toHaveLength(0);
 fireEvent.click(screen.getByRole("button",{name:"이전 기준 제출 코드 선택"}));
 const confirm=await screen.findByRole("button",{name:"선택한 코드로 복원"});
 expect(editor).toHaveValue("my current draft");fireEvent.click(confirm);
 expect(editor).toHaveValue("prior controller");
 expect(screen.queryByRole("button",{name:"공개 계약 실행 (4)"})).not.toBeInTheDocument();
});

it("opens the actual Java trace route and retains the navigation selection",async()=>{
 location.hash="#/execution-trace";mockApi();render(<App/>);
 expect(await screen.findByRole("heading",{name:"코드가 어디로 움직이는지 읽기"})).toBeInTheDocument();
 expect(screen.getByRole("navigation",{name:"주 메뉴"}).querySelector('[aria-current="page"]')).toHaveTextContent("코드 실행 흐름");
 expect(screen.getByRole("button",{name:"다음 실행 위치"})).toBeEnabled();
 expect(screen.queryByRole("button",{name:"다음 생성자 동작"})).toBeNull();
 fireEvent.click(screen.getByRole("button",{name:"전체 보기"}));
 expect(document.querySelectorAll(".trace-chapter")).toHaveLength(9);
 expect(screen.getByRole("heading",{name:"생성자와 객체 참조가 움직이는 과정"})).toBeInTheDocument();
 expect(screen.getByRole("button",{name:"다음 생성자 동작"})).toBeEnabled();
 expect(screen.getByRole("heading",{name:"반복문·재귀·예외의 실행 흐름"})).toBeInTheDocument();
 expect(screen.getByRole("button",{name:"다음 제어 흐름"})).toBeEnabled();
 expect(screen.getByRole("heading",{name:"자료구조는 왜 다르게 동작할까?"})).toBeInTheDocument();
 expect(screen.getByRole("button",{name:"다음 자료구조 동작"})).toBeEnabled();
});

it("opens an unread lesson directly and filters menu links and lesson summaries",async()=>{
 location.hash="#/home";mockApi();render(<App/>);
 expect(await screen.findByRole("link",{name:"첫 개념 읽기 →"})).toHaveAttribute("href","#/books/string-value");
 const input=screen.getByLabelText("메뉴와 단원 찾기");
 fireEvent.change(input,{target:{value:" HtTp "}});
 expect(screen.getByText("Spring HTTP 요청 흐름")).toHaveAttribute("href","#/execution-trace/http");
 fireEvent.change(input,{target:{value:"값을비교"}});
 expect(screen.getByRole("link",{name:"문자열 비교"})).toHaveAttribute("href","#/books/string-value");
 fireEvent.change(input,{target:{value:"없는메뉴123"}});
 expect(screen.getByText(/일치하는 항목이 없습니다/)).toBeVisible();
 fireEvent.keyDown(input,{key:"Escape"});
 expect(input).toHaveValue("");
 expect(screen.getByRole("navigation",{name:"주 메뉴"}).querySelectorAll(".nav-group")).toHaveLength(5);
});

it("prioritizes the next unmarked item without changing the plan",async()=>{
 location.hash="#/home";
 const step={kind:"개념",minutes:10,title:"첫 단계",reason:"복습",id:"read",href:"#/books/string-value"};
 const plan={targetTitle:"오늘",minutes:30,steps:[step,{...step,id:"run",title:"직접 풀기",href:"#/practice/1101"}]};
 const fetcher=vi.fn(async(url:string,init?:RequestInit)=>Response.json(url.endsWith("/daily-learning")?
   {day:"2026-12-07",plan,marks:["read"],targets:[],dueReviews:0,focusStats:{},activity:[],budgets:[]}:
   url.endsWith("/catalog")?{lessons:[lesson],tasks:[task]}:[]));
 vi.stubGlobal("fetch",fetcher);render(<App/>);
 expect(await screen.findByRole("link",{name:"다음 학습 시작 →"})).toHaveAttribute("href","#/practice/1101");
 expect(screen.getByRole("heading",{level:1})).toHaveTextContent("직접 풀기");
 expect(fetcher.mock.calls.every(([,init])=>!init?.method||init.method==="GET")).toBe(true);
});

it("does not infer that a learner is new when progress is unavailable",async()=>{
 location.hash="#/home";mockApi(true);render(<App/>);
 expect(await screen.findByRole("link",{name:"개념서 열기 →"})).toHaveAttribute("href","#/books");
 expect(screen.queryByText("첫 개념 읽기 →")).toBeNull();
});
