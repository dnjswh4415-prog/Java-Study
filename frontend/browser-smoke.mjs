// Exercise the built React app in real Chromium, without starting a web server.
// API is deliberately mocked here; Java API and Docker are tested separately.
import { chromium } from "playwright";
import { readFile, mkdir } from "node:fs/promises";
import path from "node:path";
const catalog = JSON.parse(
  await readFile("../src/main/resources/workbench/catalog.json", "utf8"),
);
const root = path.resolve("../target/classes/static");
await mkdir("../target/browser-check", { recursive: true });
const browser = await chromium.launch({ headless: true });
try {
  const page = await browser.newPage({
    viewport: { width: 1440, height: 1000 },
  });
  const errors = [];
  let editorDownloads=0;
  let offlineEditor=false;
  const coachRequests = [];
  let compareSamples=false,runs=0;
  const evolutionRequests = [];
  page.on("pageerror", (e) => errors.push(e.message));
  await page.route("http://workbench.test/**", async (route) => {
    const url = new URL(route.request().url());
    if(url.pathname==="/api/workbench/locker-lab"){
      if(route.request().method()!=="GET")throw Error("Unexpected sandbox execution");
      return route.fulfill({json:{enabled:false}});
    }
    if(compareSamples&&url.pathname==="/api/workbench/status")return route.fulfill({json:{enabled:true}});
    if(compareSamples&&url.pathname==="/api/workbench/tasks/1101/run"){
      const fixed=++runs===2;
      return route.fulfill({json:{id:null,taskId:1101,saved:false,correct:fixed,feedback:"fixture",
        totalTests:2,passedTests:fixed?2:0,sampleOutputs:fixed?["SAME","DIFFERENT"]:["DIFFERENT"],
        sampleDifference:fixed?null:{sample:1,line:1,column:1,actualCodePoint:68,expectedCodePoint:83}}});
    }
    if (url.pathname === "/api/workbench/commerce-evolution") {
      return route.fulfill({contentType:"application/json",body:JSON.stringify({enabled:true,revision:"browser-fixture",starter:{"A.java":"class A {}","B.java":"class B {}"},history:[{id:"old",stage:1,revision:"browser-fixture",engine:"MYSQL",status:"PASS",passed:5,total:5,sourceHash:"a".repeat(64),baselineId:null,createdAt:"2026-12-12"}]})});
    }
    if (url.pathname === "/api/workbench/commerce-evolution/history/old") {
      return route.fulfill({contentType:"application/json",body:JSON.stringify({files:{"A.java":"class A { int previous; }","B.java":"class B {}"},cases:[]})});
    }
    if (url.pathname === "/api/workbench/commerce-evolution/run") {
      evolutionRequests.push(route.request().postDataJSON());
      return route.fulfill({contentType:"application/json",body:JSON.stringify({id:"attempt",sourceHash:"a".repeat(64),result:{status:"FAIL",passed:4,total:5,cases:[{id:"inactiveAndUnknownAreNotFound",status:"FAIL"}]}})});
    }
    if (url.pathname === "/api/workbench/mysql-course") {
      const raw=JSON.parse(await readFile("../src/main/resources/mysql-course/catalog.json","utf8"));
      return route.fulfill({contentType:"application/json",body:JSON.stringify({enabled:true,units:raw.map(unit=>({unit,read:false,latest:null,gradable:!!unit.starter}))})});
    }
    if (url.pathname === "/api/workbench/mysql-course/select/run") {
      return route.fulfill({contentType:"application/json",body:JSON.stringify({passed:1,total:1,saved:false,actual:[["1","Pen"]],expected:[["1","Pen"]],feedback:"공개 데이터 통과"})});
    }
    if (url.pathname === "/api/workbench/spring-course") {
      const raw=JSON.parse(await readFile("../src/main/resources/spring-course/catalog.json","utf8"));
      return route.fulfill({contentType:"application/json",body:JSON.stringify(raw.map(({correct,explanation,...u})=>({...u,read:false,latest:null})))});
    }
    if (url.pathname === "/api/workbench/spring-course/ioc/answer") {
      const data=route.request().postDataJSON();
      return route.fulfill({contentType:"application/json",body:JSON.stringify({choice:data.choice,correct:data.choice===1,attempts:1,explanation:"실제 프로젝트에서 확인할 근거"})});
    }
    if (url.pathname === "/api/workbench/insights") {
      const next={label:"직접 구현하고 새 입력 검증",href:"#/practice/1101",reason:"최근 코딩 제출 미통과"};
      const concept={key:"JAVA_EQUALS",domain:"JAVA",title:"문자열 학습 근거",read:false,olderSubmissions:0,modes:[{mode:"CODING",label:"코딩 제출",events:2,distinctItems:1,unresolvedItems:1,unknownItems:0,due:false,latestOutcome:"NOT_PASS",latestAt:"2026-12-05T10:00:00"}],status:"REVISIT",priority:0,next,whyLearn:"값 비교의 이유",application:"상품 비교",aiEra:"AI 코드의 반례 확인"};
      return route.fulfill({contentType:"application/json",body:JSON.stringify({asOf:"2026-12-05T10:00:00",counts:{practiceAttempts:0,diagnosticItems:0,recallAssessments:0,codingSubmissions:2,readingMarks:0,conceptAiQuestions:0,courseAiQuestions:0,attemptAiExplanations:0,legacyCodingSubmissions:0},concepts:[concept],recommendations:[concept]})});
    }
    if (url.pathname === "/api/workbench/coach/status") {
      return route.fulfill({contentType: "application/json", body: JSON.stringify({enabled: true})});
    }
    if (url.pathname === "/api/workbench/coach/review") {
      coachRequests.push(route.request().postDataJSON());
      return route.fulfill({contentType: "application/json", body: JSON.stringify({
        model: "mock-local", serverObservation: null, sourceLabel: "Java 21", sourceUrl: "https://docs.oracle.com",
        answer: {observation: "정적 관찰", reason: "비교 방식 확인", whyLearn: "값 비교의 목적", whyUse: "선택의 이유",
          backend: "상품 코드 비교", aiEra: "AI 생성 코드에 반례 테스트 적용", nextStep: "직접 실행", transferQuestion: "null이면?", limits: "실행 검증 없음"}
      })});
    }
    if (url.pathname.startsWith("/api/workbench/")) {
      const data = url.pathname.endsWith("/catalog")
        ? catalog
        : url.pathname.includes("/drafts/")
          ? { code: catalog.tasks.find(t=>String(t.id)===url.pathname.split("/").pop()).starter, revision: 0 }
          : url.pathname.endsWith("/status")
            ? { enabled: false }
            : [];
      return route.fulfill({
        contentType: "application/json",
        body: JSON.stringify(data),
      });
    }
    if(url.pathname.startsWith("/learn/assets/SyntaxEditor-")){
      editorDownloads++;
      if(offlineEditor)return route.abort("failed");
    }
    const name = url.pathname.endsWith("/")
      ? url.pathname + "index.html"
      : url.pathname;
    const file = path.resolve(root, "." + name);
    if (!file.startsWith(root + path.sep))
      return route.fulfill({ status: 404 });
    try {
      return await route.fulfill({
        body: await readFile(file),
        contentType: file.endsWith(".js")
          ? "text/javascript"
          : file.endsWith(".css")
            ? "text/css"
            : "text/html",
      });
    } catch {
      return route.fulfill({ status: 404 });
    }
  });
  await page.goto("http://workbench.test/learn/#/books");
  await page.getByRole("searchbox",{name:"개념 찾아 읽기"}).fill("equals");
  await page
    .getByRole("heading", { name: "문자열: 같은 객체와 같은 값", exact: true })
    .waitFor();
  if(editorDownloads)throw Error("Book browsing loaded the syntax editor");
  await page.goto("http://workbench.test/learn/#/practice/1101");
  const editor = page.locator(".cm-content");
  await editor.waitFor();
  if(editorDownloads!==1)throw Error("Expected a single editor bundle on first use");
  await editor.click();
  await page.keyboard.press("ControlOrMeta+A");
  await page.keyboard.type("public class Main { /* KEEP_MY_CODE */ }");
  await page
    .getByRole("button", { name: "개념 다시 읽기", exact: true })
    .click();
  await page
    .getByRole("heading", { name: "==와 equals()는 묻는 것이 다릅니다" })
    .waitFor();
  if (!(await editor.innerText()).includes("KEEP_MY_CODE"))
    throw Error("Code lost while opening concept");
  await page.getByRole("button", { name: "막혔어요", exact: true }).click();
  await page.getByRole("button", { name: "다음 힌트 보기" }).click();
  if ((await page.locator(".problem-panel ol li").count()) !== 1)
    throw Error("Staged hint did not reveal exactly one item");
  if (!(await editor.innerText()).includes("KEEP_MY_CODE"))
    throw Error("Code lost while opening help");
  if (
    !(await page.getByRole("button", { name: "전체 테스트 제출" }).isDisabled())
  )
    throw Error("Disabled grader allows submit");
  await page.getByRole("button", {name: "AI 코드 코치 열기"}).click();
  const ask = page.getByRole("button", {name: "내 코드 분석 요청"});
  if (!(await ask.isDisabled()) || coachRequests.length) throw Error("AI request before consent");
  await page.getByRole("checkbox", {name: /내 PC의 Ollama/}).check();
  await ask.click();
  await page.getByText("AI 생성 코드에 반례 테스트 적용", {exact: true}).waitFor();
  if (coachRequests.length !== 1 || !coachRequests[0].code.includes("KEEP_MY_CODE") || coachRequests[0].consentToLocalAI !== true)
    throw Error("Incorrect AI code snapshot or consent");
  if (!(await editor.innerText()).includes("KEEP_MY_CODE")) throw Error("Coach changed learner code");
  await page.screenshot({path: "../target/browser-check/code-coach-desktop.png", fullPage: true});
  await editor.click();
  await page.keyboard.press("End");
  await page.keyboard.type(" ");
  await page.getByRole("button", {name: "AI 코드 코치 열기"}).waitFor();
  if (await page.getByText("AI 생성 코드에 반례 테스트 적용", {exact: true}).count()) throw Error("Stale AI analysis after edit");
  await page.screenshot({
    path: "../target/browser-check/workspace-desktop.png",
    fullPage: true,
  });
  await page.reload();
  await editor.waitFor();
  if (!(await editor.innerText()).includes("KEEP_MY_CODE"))
    throw Error("Browser recovery lost code");
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("http://workbench.test/learn/#/books");
  await page.getByRole("searchbox",{name:"개념 찾아 읽기"}).waitFor();
  if (
    await page.evaluate(
      () => document.documentElement.scrollWidth > innerWidth + 1,
    )
  )
    throw Error("Mobile page overflows horizontally");
  await page.screenshot({
    path: "../target/browser-check/books-mobile.png",
    fullPage: true,
  });
  await page.goto("http://workbench.test/learn/#/insights");
  await page.getByRole("heading",{name:"내 학습 분석",exact:true}).waitFor();
  await page.getByRole("link",{name:"직접 구현하고 새 입력 검증 →"}).first().waitFor();
  await page.getByLabel("학습 분야").selectOption("DB");
  await page.getByText("선택한 조건에 해당하는 개념이 없습니다.").waitFor();
  await page.getByLabel("학습 분야").selectOption("JAVA");
  await page.locator(".insight-concepts summary").click();
  await page.getByText("AI 코드의 반례 확인",{exact:true}).waitFor();
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Insights mobile overflow");
  await page.screenshot({path:"../target/browser-check/insights-mobile.png",fullPage:true});
  await page.getByRole("link",{name:"직접 구현하고 새 입력 검증 →"}).first().click();
  await page.locator(".cm-content").waitFor();
  await page.goto("http://workbench.test/learn/#/spring");
  await page.getByRole("heading",{name:"Spring Boot 전문 학습실",exact:true}).waitFor();
  await page.getByRole("link",{name:/순수 Java에서 IoC/}).click();
  await page.getByRole("heading",{name:"왜 배우나요?"}).waitFor();
  await page.getByRole("radio",{name:/new OrderService/}).check();
  await page.getByRole("button",{name:"예측 제출 및 해설 보기"}).click();
  await page.getByText("실제 프로젝트에서 확인할 근거").waitFor();
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Spring course mobile overflow");
  await page.screenshot({path:"../target/browser-check/spring-course-mobile.png",fullPage:true});
  await page.goto("http://workbench.test/learn/#/mysql");
  await page.getByRole("heading",{name:"MySQL 전문 학습실",exact:true}).waitFor();
  await page.getByRole("link",{name:/관계형 모델과 SELECT/}).click();
  await page.getByRole("textbox",{name:"SQL 작성"}).fill("SELECT id,name FROM products WHERE stock>0 ORDER BY id");
  await page.getByRole("button",{name:"공개 데이터 실행"}).click();
  await page.getByText("1/1 · 공개 데이터 통과").waitFor();
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("MySQL course mobile overflow");
  await page.screenshot({path:"../target/browser-check/mysql-course-mobile.png",fullPage:true});
  await page.setViewportSize({width:1440,height:1000});
  await page.goto("http://workbench.test/learn/#/project-lab");
  await page.getByRole("button",{name:"웹 학습실 열기"}).click();
  const evolutionEditor=page.locator(".cm-content");
  await evolutionEditor.waitFor();
  await evolutionEditor.click();
  await page.keyboard.press("ControlOrMeta+A");
  await page.keyboard.type("class A { int KEEP_EVOLUTION; }");
  await page.getByLabel("Java 파일 선택").selectOption("B.java");
  await page.getByLabel("Java 파일 선택").selectOption("A.java");
  if(!(await evolutionEditor.innerText()).includes("KEEP_EVOLUTION"))throw Error("Evolution file switch lost code");
  await page.getByLabel("비교 기준 제출").selectOption("old");
  await page.getByRole("button",{name:"파일 변경 비교"}).click();
  await page.getByRole("heading",{name:"이전 · A.java"}).waitFor();
  if(!(await evolutionEditor.innerText()).includes("KEEP_EVOLUTION")||evolutionRequests.length)throw Error("Comparison mutated code or ran grader");
  await page.getByRole("button",{name:"전체 계약 제출"}).click();
  await page.getByRole("button",{name:"실패 점검 안내"}).click();
  await page.getByRole("link",{name:/개념 복습/}).waitFor();
  if(evolutionRequests.length!==1||!evolutionRequests[0].files["A.java"].includes("KEEP_EVOLUTION"))throw Error("Evolution submitted incorrect snapshot");
  await page.getByRole("button",{name:"초안 저장"}).click();
  await page.screenshot({path:"../target/browser-check/evolution-editor-desktop.png",fullPage:true});
  // Fail just the optional editor chunk on a full reload and verify recovery in both directions.
  await page.goto("http://workbench.test/learn/#/practice/1101");
  await editor.waitFor();
  offlineEditor=true;
  await page.reload();
  const fallback=page.getByRole("textbox",{name:"코드 입력",exact:true});
  await fallback.waitFor();
  if(!(await fallback.inputValue()).includes("KEEP_MY_CODE"))throw Error("Fallback lost the recovered draft");
  await fallback.fill("public class Main { /* BASIC_EDIT */ }");
  offlineEditor=false;
  await page.reload();
  await editor.waitFor();
  if(!(await editor.innerText()).includes("BASIC_EDIT"))throw Error("Syntax editor lost the plain draft");
  await page.goto("http://workbench.test/learn/#/practice/2101");
  await page.reload();
  await editor.waitFor();
  if((await editor.innerText()).includes("BASIC_EDIT"))throw Error("Java draft leaked into SQL");
  await editor.click();
  await page.keyboard.press("ControlOrMeta+A");
  await page.keyboard.type("SELECT 42 AS saved_value");
  await page.reload();
  await editor.waitFor();
  if(!(await editor.innerText()).includes("saved_value"))throw Error("SQL editor lost its draft");
  compareSamples=true;
  await page.goto("http://workbench.test/learn/#/practice/1101");
  const runSample=page.getByRole("button",{name:"예제 실행",exact:true});
  await editor.waitFor();
  await runSample.click();
  await page.getByText("fixture",{exact:true}).waitFor();
  await editor.click();
  await page.keyboard.press("ControlOrMeta+A");
  await page.keyboard.type("class Main { /* repair */ }");
  await page.getByText("fixture",{exact:true}).waitFor({state:"detached"});
  await runSample.click();
  const comparison=page.getByRole("region",{name:"공개 예제 수정 비교"});
  await comparison.getByText("이번에 처음 확인").waitFor();
  await comparison.getByText("바꾼 코드 구간 보기").click();
  await comparison.getByText(/class Main .*repair/).waitFor();
  await comparison.getByText("비교 기록 지우기").click();
  await comparison.waitFor({state:"detached"});
  if(runs!==2||!(await editor.innerText()).includes("repair"))throw Error("Unexpected sample execution or edit");
  await page.setViewportSize({width:390,height:844});
  await page.goto("http://workbench.test/learn/#/locker-lab");
  await page.getByText(/그림으로 먼저 연습하기/).click();
  await page.getByText("A 입고",{exact:true}).click();
  await page.getByText("true",{exact:true}).click();
  await page.getByText("요청 후 · 1개").waitFor();
  await page.getByText("빈 편집기에 첫 테스트 넣기").click();
  if(!await page.getByText("JUnit 격리 실행",{exact:true}).isDisabled())throw Error("Inactive judge");
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error("Locker mobile overflow");
  await page.getByText(/Spring API 독립 구현/).click();
  if(await page.getByLabel("LockerController.java").inputValue())throw Error("Exam must start blank");
  await page.keyboard.press("Control+k");
  const quick=page.getByRole("searchbox",{name:"메뉴와 단원 찾기"});
  await quick.waitFor();
  await quick.fill("없는메뉴123");
  await page.getByText(/일치하는 항목이 없습니다/).waitFor();
  await quick.press("Escape");
  if(await quick.inputValue())throw Error("Query was not cleared");
  await quick.fill("http");
  await quick.press("Enter");
  await page.getByRole("heading",{name:"예약 요청은 어디까지 갈까요?"}).waitFor();
  if(await quick.isVisible())throw Error("Navigation did not close");
  await page.getByRole("button",{name:"0개 요청",exact:true}).click();
  await page.getByText("400 잘못된 요청").click();
  for(let i=0;i<3;i++)await page.getByText("다음 단계 →",{exact:true}).click();
  await page.getByText("재고 5 → 5개 · 예약 0 → 0건").waitFor();
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error("HTTP journey overflow");
  await page.goto("http://workbench.test/learn/#/execution-trace");
  await page.getByRole("button",{name:"다음 실행 위치",exact:true}).click();
  const progress=page.getByLabel("실행 흐름 진행");
  await page.getByRole("button",{name:"다음 실습 · 생성자와 참조 →"}).click();
  if(!await page.locator("#trace-memory:focus").count())throw Error("Missing focus after next lab");
  await page.getByText("백엔드 실험으로 이어가기",{exact:false}).click();
  await page.getByRole("link",{name:"Spring 예약 요청과 응답을 단계별로 추적하기"}).click();
  await page.getByRole("heading",{name:"예약 요청은 어디까지 갈까요?"}).waitFor();
  await page.goBack();
  await page.getByRole("button",{name:"이전 실습 · 메서드 호출"}).click();
  if(await progress.getAttribute("value")!=="1")throw Error("Lost JVM step on return");
  if(await page.locator(".trace-chapter").count()!==1)throw Error("Inactive lab mounted");
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error("Trace navigation overflow");
  await page.goto("http://workbench.test/learn/#/books/deep-dispatch");
  await page.locator(".java-depth").waitFor();
  if(await progress.getAttribute("value")!=="0")throw Error("Trace answers leaked into textbook");
  await page.goBack();
  await page.locator("#trace-dispatch").waitFor();
  if(await progress.getAttribute("value")!=="1")throw Error("Textbook changed trace progress");
  await page.setViewportSize({width:390,height:850});
  async function checkStack(button,count,depth){
    for(let i=0;i<count;i++)await page.getByRole("button",{name:button,exact:true}).click();
    await page.getByRole("button",{name:/코드와 호출 스택 함께 보기/}).click();
    await page.evaluate(()=>document.fonts.ready.then(()=>undefined));
    const layout=await page.locator(".trace-chapter").evaluate(chapter=>{
      const box=selector=>chapter.querySelector(selector).getBoundingClientRect();
      const top=box(".trace-controls button").top;
      const end=box(".trace-stack li:last-child").bottom;
      const row=box(".trace-active"),pane=box(".trace-source");
      return {depth:chapter.querySelectorAll(".trace-stack li").length,span:Math.round(end-top),
        visible:top>=0&&end<=innerHeight&&row.top>=pane.top&&row.bottom<=pane.bottom&&
          document.documentElement.scrollWidth<=innerWidth};
    });
    console.log(button,layout);
    if(layout.depth!==depth||!layout.visible)throw Error("Mobile source or frame clipped: "+button);
  }
  await page.getByLabel("실행 예제",{exact:true}).selectOption("super");
  await checkStack("다음 실행 위치",4,3);
  await page.getByRole("button",{name:"생성자와 참조",exact:true}).click();
  await checkStack("다음 생성자 동작",3,4);
  await page.getByRole("button",{name:"반복·재귀·예외",exact:true}).click();
  await page.getByLabel("제어 흐름 예제").selectOption("recursion");
  await checkStack("다음 제어 흐름",6,4);
  if (errors.length) throw Error(errors.join("\n"));
  console.log(
    "Chromium: built app search, real editor retention, staged hint, disabled grader, reload recovery AI consent, learner code retention, stale analysis clearing and mobile overflow checks passed. API responses mocked.",
  );
} finally {
  await browser.close();
}
