import {JavaErrorPatterns} from "./JavaErrorPatterns";
import {LearnerTrace} from "./LearnerTrace";
import {recordSample,SampleRepair} from "./SampleRepair";
import {JavaDiagnostic} from "./JavaDiagnostic";
import {TraceLibrary} from "./TraceLibrary";
import {SampleReplay} from "./SampleReplay";
import React, { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import {StudyEditor} from "./StudyEditor";
import {
  api,
  readRecovery,
  saveRecovery,
  clearRecovery,
  Catalog,
  Lesson,
  Task,
  History,
  Detail,
  Review,
  Result,
  Draft,
} from "./api";
import { CodeCoach } from "./CodeCoach";
import { LearningInsights } from "./LearningInsights";
import { SpringCourse } from "./SpringCourse";
import { SpringProject } from "./SpringProject";
const LockerLab = React.lazy(async()=>({default:(await import("./LockerLab")).LockerLab}));
import { JavaDepth } from "./JavaDepth";
import { BackendDepth } from "./BackendDepth";
import { MysqlCourse } from "./MysqlCourse";
import { UnifiedReviews } from "./UnifiedReviews";
import { MysqlPlayground } from "./MysqlPlayground";
import { PerformanceLab } from "./PerformanceLab";
import { GroundedLearning } from "./GroundedLearning";
import { AdaptivePath } from "./AdaptivePath";
import { RetentionLab } from "./RetentionLab";
import { BlankExam } from "./BlankExam";
import { ProjectLab } from "./ProjectLab";
import { ExpertCouncil } from "./ExpertCouncil";
import { AdaptiveInterview } from "./AdaptiveInterview";
import { DailyLearning } from "./DailyLearning";
import { StudyActivity } from "./StudyActivity";
import { DailyCompanion } from "./DailyCompanion";
import { GuidedLearning } from "./GuidedLearning";
import { ProgressiveProject } from "./ProgressiveProject";
import "./style.css";
function safeDecode(v:string){try{return decodeURIComponent(v);}catch{return "";}}
const msg = (e: unknown) => (e instanceof Error ? e.message : "요청 실패");
export function App() {
  const [route, setRoute] = useState(location.hash.slice(2) || "home");
  const [menuOpen, setMenuOpen] = useState(false);
  const [catalog, setCatalog] = useState<Catalog | null>(null),
    [error, setError] = useState("");
  const [progress, setProgress] = useState<string[] | null>(null),
    [history, setHistory] = useState<History[] | null>(null),
    [reviews, setReviews] = useState<Review[] | null>(null),
    [failures, setFailures] = useState<string[]>([]);
  function refresh() {
    setFailures([]);
    api<string[]>("/progress")
      .then(setProgress)
      .catch(() => {
        setProgress(null);
        setFailures((x) => [...x, "개념 읽기 기록"]);
      });
    api<History[]>("/history")
      .then(setHistory)
      .catch(() => {
        setHistory(null);
        setFailures((x) => [...x, "제출 기록"]);
      });
    api<Review[]>("/reviews")
      .then(setReviews)
      .catch(() => {
        setReviews(null);
        setFailures((x) => [...x, "복습 일정"]);
      });
  }
  useEffect(() => {
    const fn = () => {setRoute(location.hash.slice(2) || "home");setMenuOpen(false);};
    window.addEventListener("hashchange", fn);
    api<Catalog>("/catalog")
      .then(setCatalog)
      .catch((e) => setError(msg(e)));
    refresh();
    return () => window.removeEventListener("hashchange", fn);
  }, []);
  const [view, id] = route.split("/");
  const lesson = catalog?.lessons.find((x) => x.id === id),
    task = catalog?.tasks.find((x) => x.id === Number(id));
  const groups = [
    {title:"시작",items:[["home","오늘의 학습"],["guided-session","통합 학습 세션"],["progressive-project","연속 실전 프로젝트"],["insights","내 학습 분석"],["adaptive-path","나의 학습 경로"]]},
    {title:"개념과 구현",items:[["books","개념서"],["execution-trace","코드 실행 흐름"],["spring","Spring Boot 학습실"],["spring-project","Spring 실전 구현"],["locker-lab","JUnit · 보관함 실습"],["mysql","MySQL 학습실"],["practice","코딩 연습"],["grounded","공식 근거 학습실"]]},
    {title:"복습과 시험",items:[["reviews-all","통합 복습"],["retention","누적 인출 시험"],["blank-exam","백지 코딩 시험"],["interview","개인 맞춤 기술 면접"],["review","복습 노트"]]},
    {title:"실무와 AI",items:[["project-lab","실무 프로젝트 검증"],["experts","전문가 협력 학습"],["mysql-lab","MySQL 자유 실험실"],["performance","JVM·동시성 실험"]]},
    {title:"기록과 설정",items:[["history","제출 기록"],["setup","채점 설정"]]},
  ];
  const nav = groups.flatMap(g=>g.items);
  return (
    <div className="shell">
      <a className="skip" href="#content" onClick={e=>{e.preventDefault();document.getElementById("content")?.focus();}}>
        본문 바로가기
      </a>
      <aside className="sidebar">
        <a className="brand" href="#/home">
          J / 자바노트<small>LEARNING WORKBENCH</small>
        </a>
        <button className="nav-toggle" aria-controls="study-nav" aria-expanded={menuOpen} onClick={()=>setMenuOpen(x=>!x)}>{menuOpen?"학습 메뉴 닫기":"학습 메뉴 열기"}</button>
        <nav id="study-nav" aria-label="주 메뉴" className={menuOpen?"is-open":""}>
          {groups.map(g=><section className="nav-group" key={g.title} aria-label={g.title}>
            <h2>{g.title}</h2>
            {g.items.map(([key,label])=><a key={key} href={"#/"+key} onClick={()=>setMenuOpen(false)} aria-current={view===key?"page":undefined}>{label}</a>)}
          </section>)}
          <a className="mobile-focus-link" href="/focus.html">집중 타이머</a>
        </nav>
        <div className="sidebar-bottom">
          <p>
            내 PC에 남기는 공부
            <br />
            읽고, 작성하고, 다시 보기
          </p>
          <a href="/focus.html">집중 타이머 ↗</a><br />
          <a href="/java-course.html">기존 Java 심화 학습실 ↗</a>
          <br />
          <a href="/study-hub.html">기존 객관식·인출 기록 ↗</a>
          <br />
          <a href="/index.html">기존 전체 화면 ↗</a>
        </div>
      </aside>
      <div className="main">
        <header>
          학습 공간 /{" "}
          <strong>
            {nav.find((n) => n[0] === view)?.[1] || "페이지 없음"}
          </strong>
          <span className="badge">Java 21 · 로컬 전용</span>
        </header>
        <main id="content" tabIndex={-1}>
          <StudyActivity view={view} />
          <DailyCompanion route={route} />
          {view!=="home"&&view!=="guided-session"&&<p><a href="#/guided-session">통합 학습 세션으로 돌아가기 →</a></p>}
          {error ? (
            <p role="alert">
              {error}{" "}
              <button onClick={() => location.reload()}>다시 불러오기</button>
            </p>
          ) : !catalog ? (
            <p role="status">학습 자료를 불러오는 중…</p>
          ) : (
            <>
              {failures.length > 0 && (
                <div role="alert" className="notice error">
                  {failures.join(", ")} 조회 실패.{" "}
                  <button onClick={refresh}>다시 조회</button>
                </div>
              )}
              {view === "home" ? (
                <>
                  <Title
                    title="오늘은 어떤 코드를 직접 만들어 볼까요?"
                    text="개념을 읽고 → 직접 작성하고 → 테스트하고 → 다시 꺼내 보기"
                  />
                  <DailyLearning />
                  <section className="card"><h2>실전 통합 학습</h2><p>Spring 트랜잭션 8단계 · 실제 평가 기록에 따라 이어서 진행</p><a className="button" href="#/guided-session">통합 학습 세션 열기 →</a> · <a href="#/progressive-project">연속 실전 프로젝트 열기 →</a></section>
                  <details className="card"><summary>기존 개념서 및 학습 기록 바로가기</summary><div className="dashboard">
                    <section className="continue-card">
                      <span className="eyebrow">이어서 학습하기</span>
                      <h2>
                        {
                          (
                            catalog.lessons.find(
                              (l) => !progress?.includes(l.id),
                            ) || catalog.lessons[0]
                          ).title
                        }
                      </h2>
                      <p>완료 표시는 읽기 기록이며 실력 판정이 아닙니다.</p>
                      <a
                        className="button"
                        href={
                          "#/books/" +
                          (
                            catalog.lessons.find(
                              (l) => !progress?.includes(l.id),
                            ) || catalog.lessons[0]
                          ).id
                        }
                      >
                        개념부터 시작하기 →
                      </a>
                    </section>
                    <section className="card">
                      <h2>나의 학습 기록</h2>
                      <p>
                        읽기 표시 <strong>{progress?.length ?? "—"}</strong> /{" "}
                        {catalog.lessons.length}장
                      </p>
                      <p>
                        최근 제출 <strong>{history?.length ?? "—"}</strong>건 ·
                        최대 30건 조회
                      </p>
                      <p>
                        기한이 된 코딩 복습{" "}
                        <strong>
                          {reviews?.filter((r) => r.due).length ?? "—"}
                        </strong>
                        문제
                      </p>
                    </section>
                  </div>
                  <section className="card insight-home"><h2>내 학습 기록에서 다음 공부 찾기</h2><p>최근 오답, 인출 자기평가, 코딩 결과와 복습 기한을 함께 확인하세요.</p><a className="button" href="#/insights">내 학습 분석 열기 →</a></section>
                  <section className="card insight-home"><h2>Spring Boot 전문 학습실</h2><p>순수 Java에서 Spring으로 · 실제 프로젝트 테스트와 실무 응용까지</p><a className="button" href="#/spring">Spring Boot 공부하기 →</a></section>
                  <section className="card insight-home"><h2>실무 프로젝트 검증</h2><p>회원·JWT·상품·주문·모의 결제, 실제 MySQL 계약 테스트</p><a className="button" href="#/project-lab">실무 프로젝트 열기 →</a></section>
                  <section className="card insight-home"><h2>MySQL 전문 학습실</h2><p>실제 MySQL 8.4에서 SQL을 채점하고 트랜잭션·인덱스를 검증하세요.</p><a className="button" href="#/mysql">MySQL 공부하기 →</a></section>
                  <h2>개념과 실습을 함께</h2>
                  <LessonGrid lessons={catalog.lessons} progress={progress} />
                  <p className="notice">
                    현재 워크벤치는 Java 26장·H2 SQL 2장입니다. Spring Boot 10장·MySQL 11장은 전문 학습실에서 공부할 수 있습니다. AI 없이 읽고
                    작성·저장할 수 있습니다.
                  </p></details>
                </>
              ) : view === "guided-session" ? (
                <GuidedLearning />
              ) : view === "progressive-project" ? (
                <ProgressiveProject />
              ) : view === "insights" ? (
                <LearningInsights />
              ) : view === "adaptive-path" ? (
                <AdaptivePath key={id||"all"} initialTarget={id} />
              ) : view === "grounded" ? (
                <GroundedLearning key={route} initialDomain={id} initialQuestion={safeDecode(route.split("/")[2]||"")} />
              ) : view === "execution-trace" ? (
                <TraceLibrary/>
              ) : view === "performance" ? (
                <PerformanceLab />
              ) : view === "mysql-lab" ? (
                <MysqlPlayground />
              ) : view === "mysql" ? (
                <MysqlCourse key={id || "list"} unitId={id} />
              ) : view === "locker-lab" ? (
                <React.Suspense fallback={<p>실습실 여는 중…</p>}><LockerLab /></React.Suspense>
              ) : view === "spring-project" ? (
                <SpringProject key={route} challengeId={id} initialEngine={route.split("/")[2]} sourceAttemptId={route.split("/")[3]} />
              ) : view === "spring" ? (
                <SpringCourse key={id || "list"} unitId={id} />
              ) : view === "books" ? (
                lesson ? (
                  <Reader
                    key={lesson.id}
                    lesson={lesson}
                    completed={!!progress?.includes(lesson.id)}
                    complete={async () => {
                      await api("/progress/" + lesson.id, "PUT");
                      refresh();
                    }}
                  />
                ) : id ? (
                  <Missing />
                ) : (
                  <>
                    <Title
                      title="나의 첫 개념서"
                      text="설명·예제·흔한 실수와 코딩 실습을 찾아 읽으세요."
                    />
                    <LessonGrid lessons={catalog.lessons} progress={progress} />
                  </>
                )
              ) : view === "practice" ? (
                task ? (
                  <Editor
                    key={task.id}
                    task={task}
                    lesson={
                      catalog.lessons.find((l) => l.id === task.lessonId)!
                    }
                    onSubmit={refresh}
                  />
                ) : id ? (
                  <Missing />
                ) : (
                  <>
                    <Title
                      title="코딩 연습"
                      text="직접 작성하고 예제 실행과 전체 테스트 제출로 확인하세요."
                    />
                    <p className="notice">
                      실제 실행은 Docker가 필요합니다. 준비 전에도 작성·초안
                      저장은 가능합니다. <a href="#/setup">준비 방법 →</a>
                    </p>
                    {catalog.tasks.map((t) => (
                      <a
                        className="card task-row"
                        href={"#/practice/" + t.id}
                        key={t.id}
                      >
                        <div>
                          <span className="eyebrow">{t.language}</span>
                          <h2>{t.title}</h2>
                          <small>
                            예제 {t.samples.length}개 · 전체 테스트{" "}
                            {t.totalTests}개
                          </small>
                        </div>
                        <span>→</span>
                      </a>
                    ))}
                  </>
                )
              ) : view === "history" ? (
                <HistoryView history={history} tasks={catalog.tasks} />
              ) : view === "interview" ? (
                <AdaptiveInterview key={id||"all"} initialCase={id} />
              ) : view === "experts" ? (
                <ExpertCouncil />
              ) : view === "project-lab" ? (
                <ProjectLab />
              ) : view === "blank-exam" ? (
                <BlankExam />
              ) : view === "retention" ? (
                <RetentionLab key={id||"all"} initialNode={id} />
              ) : view === "reviews-all" ? (
                <UnifiedReviews />
              ) : view === "review" ? (
                <>
                  <Title
                    title="코딩 복습 노트"
                    text="통과 시 2일 뒤, 미통과 시 1일 뒤. 단순 규칙이며 숙련도 판정이 아닙니다."
                  />
                  <p className="notice">
                    기한 전 반복 제출로 기존 복습일을 뒤로 미루지 않습니다.
                    객관식·인출 결과와 합산하지 않으며 날짜는 서버 PC
                    기준입니다.
                  </p>
                  {reviews === null ? (
                    <p>일정 조회 중 또는 실패</p>
                  ) : reviews.length === 0 ? (
                    <Empty text="아직 코딩 복습이 없어요. 전체 테스트 제출 뒤 일정이 생깁니다." />
                  ) : (
                    reviews.map((r) => (
                      <a
                        key={r.taskId}
                        className="card task-row"
                        href={"#/practice/" + r.taskId}
                      >
                        <span>
                          {catalog.tasks.find((t) => t.id === r.taskId)
                            ?.title || r.taskId}
                        </span>
                        <span>
                          {r.due ? "복습할 시간" : "예정"} · {r.dueDate} →
                        </span>
                      </a>
                    ))
                  )}
                </>
              ) : view === "setup" ? (
                <Setup />
              ) : (
                <Missing />
              )}
            </>
          )}
        </main>
        <footer>
          학습 기록은 로컬 H2에 저장됩니다. AI는 필수가 아닙니다. 인증 없는 앱을
          인터넷에 공개하지 마세요.
        </footer>
      </div>
    </div>
  );
}
function Title({ title, text }: { title: string; text: string }) {
  return (
    <div className="page-heading">
      <p className="eyebrow">작은 이해를 실행 가능한 코드로</p>
      <h1>{title}</h1>
      <p className="muted">{text}</p>
    </div>
  );
}
function Missing() {
  return (
    <div role="alert">
      <h1>자료를 찾을 수 없습니다.</h1>
      <a href="#/home">학습 홈으로</a>
    </div>
  );
}
function Empty({ text }: { text: string }) {
  return (
    <div className="card">
      <p>{text}</p>
      <a href="#/practice">코딩 문제 둘러보기 →</a>
    </div>
  );
}
function LessonGrid({
  lessons,
  progress,
}: {
  lessons: Lesson[];
  progress: string[] | null;
}) {
  const [filter, setFilter] = useState("ALL"),
    [query, setQuery] = useState("");
  const found = lessons.filter(
    (l) =>
      (filter === "ALL" || l.topic === filter) &&
      [l.title, l.summary, ...l.sections.map((s) => s.body)]
        .join(" ")
        .toLowerCase()
        .includes(query.trim().toLowerCase()),
  );
  return (
    <>
      <label className="search-label">
        개념 찾아 읽기
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="예: equals, null, GROUP BY"
        />
      </label>
      <div className="filters">
        {["ALL", "JAVA", "SQL"].map((f) => (
          <button
            key={f}
            aria-pressed={filter === f}
            onClick={() => setFilter(f)}
          >
            {f === "ALL" ? "전체" : f}
          </button>
        ))}
      </div>
      <div className="lesson-grid">
        {found.length === 0 && (
          <p role="status">검색 결과가 없습니다. 다른 키워드를 입력하세요.</p>
        )}
        {found.map((l) => (
          <a key={l.id} className="card lesson-card" href={"#/books/" + l.id}>
            <span className="eyebrow">
              {l.topic} /{" "}
              {progress === null
                ? "기록 조회 중"
                : progress.includes(l.id)
                  ? "읽기 표시 완료"
                  : "학습 전"}
            </span>
            <h3>{l.title}</h3>
            <p className="muted">{l.summary}</p>
            <small>개념 + 예제 + 코딩 실습 ↗</small>
          </a>
        ))}
      </div>
    </>
  );
}
function ConceptBody({ lesson: l }: { lesson: Lesson }) {
  return (
    <>
      {l.sections.map((s) => (
        <section key={s.title}>
          <h2>{s.title}</h2>
          <p>{s.body}</p>
        </section>
      ))}
      <h2>코드로 확인하기</h2>
      <pre>{l.example}</pre>
      <h3>예상 출력</h3>
      <pre className="output">{l.output}</pre>
      <div className="notice warm">
        <strong>자주 하는 실수</strong>
        <p>{l.pitfall}</p>
      </div>
      <a href={l.sourceUrl} target="_blank" rel="noreferrer">
        {l.sourceLabel} ↗
      </a>
    </>
  );
}
function Reader({
  lesson: l,
  completed,
  complete,
}: {
  lesson: Lesson;
  completed: boolean;
  complete: () => Promise<void>;
}) {
  const [busy, setBusy] = useState(false),
    [error, setError] = useState("");
  return (
    <article className="reader">
      <a href="#/books">← 개념서 목록</a>
      <Title title={l.title} text={l.summary} />
      <section className="goals">
        <h2>이 장의 목표</h2>
        <ul>
          {l.goals.map((g) => (
            <li key={g}>{g}</li>
          ))}
        </ul>
      </section>
      <ConceptBody lesson={l} />
      {l.topic==="JAVA"&&<JavaDepth key={l.id} lessonId={l.id} sourceUrl={l.sourceUrl}/> }
      {["sql-group","sql-having"].includes(l.id)&&<BackendDepth key={l.id} domain="H2" unitId={l.id} sourceUrl={l.sourceUrl} verifyText={"기존 H2 문제 "+l.taskId}/>}
      {l.id.startsWith("deep-") && <p><a href={"/java-course.html#" + l.id.slice(5)}>심화 학습실에서 디버깅·응용 문제와 AI 질문 열기 ↗</a></p>}
      <section className="card">
        <h2>스스로 설명해 보기</h2>
        <p>{l.checkQuestion}</p>
        <details>
          <summary>생각한 뒤 참고 설명 보기</summary>
          <p>{l.checkAnswer}</p>
        </details>
      </section>
      <p className="muted small">
        직접 작성한 학습 자료 · {l.revision} · 전문가 검토와 학습 효과 검증은
        미수행
      </p>
      <div className="actions">
        <button
          disabled={busy || completed}
          onClick={async () => {
            setBusy(true);
            try {
              await complete();
            } catch (e) {
              setError(msg(e));
            } finally {
              setBusy(false);
            }
          }}
        >
          {completed ? "읽기 표시 완료" : "읽었다고 표시"}
        </button>
        <a className="button" href={"#/practice/" + l.taskId}>
          직접 코딩해 보기 →
        </a>
      </div>
      {error && <p role="alert">{error}</p>}
    </article>
  );
}
function Editor({
  task: t,
  lesson,
  onSubmit,
}: {
  task: Task;
  lesson: Lesson;
  onSubmit: () => void;
}) {
  const [draft, setDraft] = useState<Draft | null>(null),
    [notice, setNotice] = useState(""),
    [error, setError] = useState(""),
    [busy, setBusy] = useState(false),
    [enabled, setEnabled] = useState(false),
    [result, setResult] = useState<Result | null>(null),
    [samples,setSamples] = useState<ReturnType<typeof recordSample>>(null),
    [panel, setPanel] = useState("problem"),
    [hintCount, setHintCount] = useState(0),
    [coachOpen, setCoachOpen] = useState(false);
  useEffect(() => {
    let live = true;
    api<Draft>("/drafts/" + t.id)
      .then((d) => {
        if (!live) return;
        const recovered = readRecovery(t.id);
        setDraft(recovered || d);
        if (recovered)
          setNotice("미저장 복구본을 불러왔습니다. DB 저장으로 확정하세요.");
      })
      .catch((e) => {
        if (live) setError(msg(e));
      });
    api<{ enabled: boolean }>("/status")
      .then((s) => {
        if (live) setEnabled(s.enabled);
      })
      .catch(() => {
        if (live) setNotice("채점 상태 조회 실패. 작성·저장은 가능합니다.");
      });
    return () => {
      live = false;
    };
  }, [t.id]);
  async function save() {
    if (!draft) return;
    setBusy(true);
    setError("");
    try {
      const saved = await api<Draft>("/drafts/" + t.id, "PUT", draft);
      setDraft(saved);
      clearRecovery(t.id);
      setNotice("초안을 DB에 저장했습니다.");
    } catch (e) {
      setError(msg(e));
    } finally {
      setBusy(false);
    }
  }
  async function evaluate(submit: boolean) {
    if (!draft) return;
    setBusy(true);
    setError("");
    setResult(null);
    if(submit)setSamples(null);
    setCoachOpen(false);
    try {
      const r = await api<Result>(
        "/tasks/" + t.id + (submit ? "/submit" : "/run"),
        "POST",
        { code: draft.code },
      );
      if(!submit)setSamples(old=>recordSample(old,t,draft.code,r));
      setResult(r);
      if (r.saved) onSubmit();
    } catch (e) {
      setError(msg(e));
    } finally {
      setBusy(false);
    }
  }
  return (
    <>
      <div className="workspace-heading">
        <a href="#/practice">← 코딩 연습</a>
        <span>읽기 → 작성 → 테스트 → 복습</span>
      </div>
      <div className="workspace">
        <article className="problem-panel card">
          <span className="eyebrow">{t.language} / 직접 구현하기</span>
          <h1>{t.title}</h1>
          <div className="filters" aria-label="학습 패널">
            {[
              ["problem", "문제"],
              ["concept", "개념 다시 읽기"],
              ["help", "막혔어요"],
            ].map(([key, label]) => (
              <button
                key={key}
                aria-pressed={panel === key}
                onClick={() => setPanel(key)}
              >
                {label}
              </button>
            ))}
          </div>
          {panel === "concept" ? (
            <ConceptBody lesson={lesson} />
          ) : panel === "help" ? (
            <>
              <h2>한 단계씩 생각해 보기</h2>
              <p>AI가 아닌 미리 작성된 문제별 힌트입니다.</p>
              <ol>
                {t.hints.slice(0, hintCount).map((h) => (
                  <li key={h}>{h}</li>
                ))}
              </ol>
              <button
                disabled={hintCount >= t.hints.length}
                onClick={() => setHintCount((n) => n + 1)}
              >
                {hintCount >= t.hints.length
                  ? "힌트를 모두 확인했어요"
                  : "다음 힌트 보기"}
              </button>
              <h3>오류를 읽는 순서</h3>
              <ul>
                <li>컴파일 오류: Main 클래스·괄호·세미콜론·import 확인</li>
                <li>출력 불일치: 빈 값·공백·대소문자·중복·경계값 확인</li>
                <li>Docker 오류: 학습 코드의 오답이 아닌 실행 환경 문제</li>
              </ul>
              <button onClick={() => setPanel("concept")}>
                관련 개념 다시 읽기
              </button>
              <p>오른쪽 작성 코드는 그대로 유지됩니다.</p>
            </>
          ) : (
            <>
              <p>{t.description}</p>
              <h2>예제</h2>
              {t.samples.map((s, i) => (
                <section key={i}>
                  <h3>예제 {i + 1}</h3>
                  {t.language === "JAVA" && (
                    <>
                      <small>입력</small>
                      <pre className="output">{s.input || "(빈 입력)"}</pre>
                    </>
                  )}
                  <small>
                    예상 출력 {t.language === "SQL" ? "· 열 구분은 탭" : ""}
                  </small>
                  <pre className="output">{s.expected}</pre>
                </section>
              ))}
              <button onClick={() => setPanel("help")}>
                막혔어요 · 단계별 힌트
              </button>
              <p className="muted small">
                예제 실행은 이력을 저장하지 않습니다. 전체 제출은 문제
                스냅샷·코드·결과를 저장하고 복습을 예약합니다. {t.totalTests}개
                테스트 통과는 완전한 정답 증명이 아닙니다.
              </p>
            </>
          )}
        </article>
        <section className="editor-panel card" aria-label="코드 작성 영역">
          <div className="editor-toolbar">
            <strong>{t.language === "JAVA" ? "Main.java" : "query.sql"}</strong>
            <button disabled={!draft || busy} onClick={save}>
              초안 DB 저장
            </button>
          </div>
          {draft ? (
            <StudyEditor
              value={draft.code}
              language={t.language}
              editable={!busy}
              label="코드 입력"
              onChange={(code) => {
                const next = { ...draft, code };
                setDraft(next);
                setResult(null);
                setCoachOpen(false);
                setNotice(
                  saveRecovery(t.id, next)
                    ? "작성 중 · 브라우저 복구본 보관됨 · DB 저장 전"
                    : "복구본 저장 실패. 코드를 복사하거나 DB에 저장하세요.",
                );
              }}
            />
          ) : (
            <p role="status">
              {error
                ? "초안 조회 실패. 화면을 다시 열어 주세요."
                : "초안 불러오는 중…"}
            </p>
          )}
          <p className="editor-status" role="status">
            {notice ||
              "초안은 DB 저장 버튼으로 보관하세요. 비밀·개인정보를 입력하지 마세요."}
          </p>
          {t.language==="JAVA" && <details>
            <summary>내 코드에서 변수 변화를 비교하려면?</summary>
            <p>같은 화면에서 예제를 두 번 실행하면 직전 코드와 공개 예제별 결과를 비교합니다. 전체 제출이나 화면 이동으로 비교 기록이 지워집니다.</p>
            <p>예를 들어 7번째 줄의 total 값을 보고 싶다면 그 지점에 아래 출력을 추가하고 예제 실행을 누르세요. 실제 변수명과 줄 번호에 맞게 바꾸세요.</p>
            <pre>{'System.out.println("@step 7 total=" + total);'}</pre>
            <p>추가 출력도 결과에 포함되어 예제가 불일치할 수 있습니다. 디버깅 후 출력문을 지우고 다시 실행하세요. 비밀 정보는 출력하지 마세요.</p>
          </details>}
          {draft&&t.language==="JAVA"&&<LearnerTrace task={t} code={draft.code} enabled={enabled} busy={busy} setBusy={setBusy}/>}
          {samples&&(!result||!samples.previous)&&<div className="notice">
            <p>다음 예제 실행에서 직전 코드와 결과를 비교합니다. 전체 제출 또는 문제 이동 시 비교 기록이 사라집니다.</p>
            <button disabled={busy} onClick={()=>setSamples(null)}>비교 기록 지우기</button>
          </div>}
          <div className="execution">
            <span className="badge">
              {enabled
                ? "격리 채점 ON · Docker 작동 여부는 별도"
                : "격리 채점 OFF"}
            </span>
            <div className="actions">
              <button
                disabled={!draft || busy || !enabled}
                onClick={() => evaluate(false)}
              >
                예제 실행
              </button>
              <button
                className="primary"
                disabled={!draft || busy || !enabled}
                onClick={() => evaluate(true)}
              >
                {busy ? "처리 중…" : "전체 테스트 제출"}
              </button>
            </div>
          </div>
          {!enabled && (
            <p className="notice">
              채점하려면 Docker 준비가 필요합니다.{" "}
              <a href="#/setup">설정 안내 →</a>
            </p>
          )}
          {error && (
            <p className="notice error" role="alert">
              {error}
            </p>
          )}
          {result && (
            <section
              className={"result " + (result.correct ? "pass" : "fail")}
              aria-live="polite"
            >
              <h2>
                {result.correct ? "테스트 통과" : "다시 살펴볼 부분이 있어요"} ·{" "}
                {result.passedTests}/{result.totalTests}
              </h2>
              <pre className="output">{result.feedback}</pre>
              {result.saved&&t.language==="JAVA"&&<JavaErrorPatterns key={result.id} taskId={t.id}/>}
              {!result.saved&&<SampleRepair history={samples} clear={()=>setSamples(null)}/>}
              {draft && !result.saved && t.language==="JAVA" && result.sampleDiagnostic && <JavaDiagnostic source={draft.code} diagnostic={result.sampleDiagnostic} sample={result.passedTests+1}/>}
              {draft && !result.saved && t.language==="JAVA" && result.sampleOutputs?.length ?
                <SampleReplay source={draft.code} outputs={result.sampleOutputs} samples={t.samples} difference={result.sampleDifference}/> : null}
              <p>
                {result.saved
                  ? "제출 이력·복습 일정 저장됨"
                  : "예제 실행 · 이력 미저장"}
              </p>
              <button
                onClick={() => setPanel(result.correct ? "concept" : "help")}
              >
                {result.correct ? "관련 개념 확인" : "힌트와 개념으로 돌아가기"}
              </button>
            </section>
          )}
          {draft && (
            <section className="coach-entry" aria-label="AI 코드 학습">
              <button aria-expanded={coachOpen} onClick={() => setCoachOpen(v => !v)} disabled={busy}>
                {coachOpen ? "AI 코드 코치 닫기" : "AI 코드 코치 열기"}
              </button>
              <p className="muted small">왜 배우고 사용하는지, 실무와 AI 시대에 어떻게 응용하는지 함께 이해합니다.</p>
              {coachOpen && <CodeCoach taskId={t.id} code={draft.code} result={result} />}
            </section>
          )}
        </section>
      </div>
    </>
  );
}
function HistoryView({
  history,
  tasks,
}: {
  history: History[] | null;
  tasks: Task[];
}) {
  const [detail, setDetail] = useState<Detail | null>(null),
    [error, setError] = useState("");
  return (
    <>
      <Title
        title="제출 기록"
        text="최근 30건. 기록을 열면 당시 문제와 작성 코드를 확인합니다."
      />
      {error && <p role="alert">{error}</p>}
      {history === null ? (
        <p>기록 조회 중 또는 실패</p>
      ) : history.length === 0 ? (
        <Empty text="첫 코드를 기다리고 있어요. 전체 테스트 제출 뒤 기록이 남습니다." />
      ) : (
        history.map((h) => (
          <button
            className="card task-row"
            key={h.id}
            onClick={async () => {
              try {
                setDetail(await api<Detail>("/history/" + h.id));
                setError("");
              } catch (e) {
                setError(msg(e));
              }
            }}
          >
            <span>
              {tasks.find((t) => t.id === h.taskId)?.title || h.taskId}
              <small>{h.createdAt.replace("T", " ")}</small>
            </span>
            <span>
              {h.passedTests}/{h.totalTests} · 열기 →
            </span>
          </button>
        ))
      )}
      {detail && (
        <section className="card">
          <button onClick={() => setDetail(null)}>기록 닫기</button>
          <h2>제출 #{detail.id} · 당시 문제</h2>
          <p>{(JSON.parse(detail.taskSnapshot) as Task).description}</p>
          <pre>{detail.code}</pre>
          <pre className="output">{detail.feedback}</pre>
          <a href={"#/practice/" + detail.taskId}>현재 문제 다시 풀기 →</a>
        </section>
      )}
    </>
  );
}
function Setup() {
  return (
    <article className="reader">
      <Title
        title="실제 코드를 실행하려면"
        text="작성 코드를 Spring 서버 안에서 실행하지 않습니다. Docker가 없으면 실행은 차단됩니다."
      />
      <p className="notice">
        개념 읽기·초안 저장은 Docker 없이 가능합니다. Windows Docker Desktop의
        Linux 컨테이너 환경에서 직접 확인해야 합니다.
      </p>
      <h2>1. Docker 준비</h2>
      <p>
        Docker를 켜고 프로젝트 루트에서 다음을 실행하세요. IntelliJ Maven의 Run
        Anything에서도 첫 명령을 실행할 수 있습니다.
      </p>
      <pre>
        {
          "mvn dependency:copy-dependencies -DincludeArtifactIds=h2 -DincludeScope=runtime -DoutputDirectory=grader-image/lib\ndocker build -t java-study-judge:0.6.0 -t java-study-judge:trace-1 grader-image"
        }
      </pre>
      <h2>2. 채점 활성화</h2>
      <p>
        앱을 종료하고 IntelliJ Run → Edit Configurations → StudyCoachApplication
        → Environment variables에 아래 값을 추가한 뒤 ▶로 한 번만 실행하세요.
      </p>
      <pre>GRADER_ENABLED=true</pre>
      <p>
        항목이 없다면 Modify options에서 Environment variables를 표시하세요.
      </p>
      <h2>3. 평소 실행</h2>
      <p>
        최초 또는 clean 후 Maven generate-resources로 React 화면을 빌드하세요.
        필요한 Node는 Maven이 자동 준비합니다. 이후 StudyCoachApplication의 ▶를
        누르고 /learn/에 접속하세요.
      </p>
      <h2>안전과 한계</h2>
      <ul>
        <li>
          Java 21 컨테이너 / SQL은 H2입니다. PostgreSQL 서버 채점은 아닙니다.
        </li>
        <li>
          네트워크 차단·읽기 전용 파일시스템·CPU·메모리·프로세스·12초 제한을
          적용합니다. 완전한 보안 경계는 아닙니다.
        </li>
        <li>타인의 코드를 받거나 인터넷에 공개하지 마세요.</li>
        <li>
          업데이트 전 앱을 완전히 종료하고 study-coach-db.mv.db를 백업하세요.
        </li>
        <li>임시 메모리 DB에서는 종료하면 기록이 사라집니다.</li>
      </ul>
      <a href="/grader.html">기존 채점 화면 ↗</a>
    </article>
  );
}
const root = document.getElementById("root");
if (root) createRoot(root).render(<App />);
