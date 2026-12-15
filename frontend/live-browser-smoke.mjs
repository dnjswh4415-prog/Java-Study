// Real browser + real Spring HTTP + a disposable H2 DB. No AI or external payments.
import {chromium} from "playwright";
import {spawn} from "node:child_process";
import {mkdir,writeFile} from "node:fs/promises";
import path from "node:path";
const root=path.resolve("..");
const output=path.join(root,"target","live-browser-check");
await mkdir(output,{recursive:true});
const jar=path.join(root,"target","java-study-coach-0.8.0.jar");
const server=spawn("java",["-jar",jar,"--server.address=127.0.0.1","--server.port=18081","--spring.datasource.url=jdbc:h2:mem:live-browser;DB_CLOSE_DELAY=-1","--coach.local-ai.enabled=false","--coach.semantic-search.enabled=false","--coach.grader.enabled=false","--coach.spring-project.enabled=false","--coach.mysql-course.enabled=false","--coach.mysql-playground.enabled=false","--coach.ai.global-local-limit=0","--coach.ai.global-cloud-limit=0","--coach.ai.global-embedding-limit=0","--coach.ai.openai.api-key=","--coach.ai.anthropic.api-key="],{cwd:root,stdio:["ignore","pipe","pipe"]});
let log="";for(const stream of [server.stdout,server.stderr])stream.on("data",d=>{log=(log+d.toString()).slice(-100000)});
const base="http://127.0.0.1:18081";
let browser,page;
try{
 let ready=false;
 for(let i=0;i<120;i++){
  if(server.exitCode!==null)throw Error("Spring exited "+server.exitCode);
  try{const r=await fetch(base+"/api/workbench/catalog",{signal:AbortSignal.timeout(1000)});if(r.ok){ready=true;break}}catch{}
  await new Promise(r=>setTimeout(r,500));
 }
 if(!ready)throw Error("Spring not ready");
 const entry=await fetch(base+"/learn/");const html=await entry.text();
 if(!entry.ok||!html.includes("id=\"root\""))throw Error("Unexpected SPA entry: HTTP "+entry.status+" "+html.slice(0,300));
 browser=await chromium.launch({headless:true});
 page=await browser.newPage({viewport:{width:1440,height:900}});
 const errors=[];page.on("pageerror",e=>errors.push(e.message));
 const failed=[];page.on("response",r=>{if(r.url().startsWith(base+"/")&&(r.status()>=500||r.url().includes("/learn/assets/")&&r.status()>=400))failed.push(r.status()+" "+r.url())});
 await page.goto(base+"/learn/#/home");
 await page.getByRole("heading",{name:"오늘의 맞춤 학습 계획"}).waitFor();
 await page.getByRole("link",{name:"첫 개념 읽기 →"}).waitFor();
 await page.getByRole("link",{name:"Spring 요청 추적",exact:true}).click();
 await page.getByText("201 생성 성공").click();
 for(let i=0;i<8;i++)await page.getByText("다음 단계 →",{exact:true}).click();
 await page.getByText("재고 5 → 3개 · 예약 0 → 1건").waitFor();
 await page.goto(base+"/learn/#/home");
 await page.getByLabel("학습 목표",{exact:true}).selectOption("deep-numbers");
 await page.getByRole("button",{name:"오늘의 계획 만들기"}).click();
 await page.getByText("오늘의 활동 체크 0/4").waitFor();
 // The checkbox is controlled by an asynchronous persisted response. Click and wait for the saved count, then assert state.
 await page.getByRole("checkbox",{name:"활동 완료 (직접 표시)"}).first().click();
 await page.getByText("오늘의 활동 체크 1/4").waitFor();
 if(!await page.getByRole("checkbox",{name:"활동 완료 (직접 표시)"}).first().isChecked())throw Error("Saved checkbox did not reflect persisted state");
 await page.reload();
 await page.getByText("오늘의 활동 체크 1/4").waitFor();
 await page.getByText("장기 계획 및 이력",{exact:true}).click();
 await page.getByRole("button",{name:"장기 계획 계산 / 갱신",exact:true}).click();
 await page.getByRole("button",{name:"현재 기록으로 장기 목표 저장",exact:true}).click();
 await page.getByText("장기 계획 저장 완료.",{exact:false}).waitFor();
 await page.getByRole("button",{name:"저장된 계획 조회",exact:true}).click();
 const savedSelector=page.getByLabel("계획 버전 선택");
 await savedSelector.locator("option").nth(1).waitFor({state:"attached"});
 await savedSelector.selectOption({index:1});
 await page.getByText(/활동 표시 0\//).waitFor();
 await page.getByText("학습 성과 및 근거 분석",{exact:true}).click();
 await page.getByRole("button",{name:"성과 비교 조회",exact:true}).click();
 await page.getByText("공통 문항 없음 · 변화 미측정").first().waitFor();
 await page.screenshot({path:path.join(output,"home-desktop.png"),fullPage:true});
 await page.getByRole("link",{name:"다음 학습 시작 →",exact:true}).click();
 await page.getByRole("button",{name:"오늘의 학습 이어가기",exact:true}).click();
 await page.getByRole("button",{name:"현재 계획 활동 완료 표시",exact:true}).click();
 await page.getByText(/활동 표시 2\/4/).waitFor();
 await page.getByRole("link",{name:"오늘 계획으로 돌아가기",exact:true}).click();
 await page.getByText("오늘의 활동 체크 2/4").waitFor();
 await page.goto(base+"/learn/#/interview/deep-numbers");
 await page.getByRole("button",{name:"기술 면접 시작"}).click();
 await page.getByLabel("예측할 Java 코드").filter({hasText:"long early"}).waitFor();
 await page.getByRole("textbox",{name:"면접 답변"}).fill("정수 연산은 표현 범위와 연산 타입을 확인해야 합니다.");
 await page.getByRole("button",{name:"답변 제출 · 꼬리 질문"}).click();
 await page.getByRole("textbox",{name:"꼬리 질문 답변"}).waitFor();
 if(await page.getByRole("heading",{name:"참고 답안",exact:true}).count())throw Error("reference leaked before followup");
 await page.getByRole("textbox",{name:"꼬리 질문 답변"}).fill("경계값으로 오버플로를 확인하고 long의 범위도 검증합니다.");
 await page.getByRole("button",{name:"꼬리 답변 제출 · 해설"}).click();
 await page.getByRole("heading",{name:"참고 답안",exact:true}).waitFor();
 for(const label of ["기술 정확성","동작 원리·선택 이유","실무 적용·실패 조건","반례·AI 코드 검증"])await page.getByLabel(label,{exact:true}).selectOption("1");
 await page.getByRole("button",{name:"자기평가 저장 및 복습 등록"}).click();
 await page.getByRole("heading",{name:"면접 완료"}).waitFor();
 // Use the actual browser route to validate the persisted review independent of any guessed endpoint.
 await page.getByRole("link",{name:"통합 복습 →"}).click();
 await page.locator("a.task-row").filter({hasText:"기술 면접 자기평가"}).first().waitFor();
 // Exercise the actual RAG runtime API through the browser with every AI budget set to zero.
 await page.goto(base+"/learn/#/grounded");
 const question=page.getByRole("textbox",{name:"공부하고 싶은 질문"});
 await question.fill("stream 지연 실행");
 await page.getByRole("button",{name:"공식 근거 검색"}).click();
 const streamCard=page.locator("section.card").filter({has:page.getByRole("heading",{name:"Stream의 지연 실행",exact:true})});
 await streamCard.getByRole("button",{name:"실제 동작 검증"}).click();
 await streamCard.getByText("관찰: before=0, after=2, values=[2]",{exact:true}).waitFor();
 await page.getByLabel("기술 범위").selectOption("SPRING");
 if(await page.getByText("관찰: before=0, after=2, values=[2]",{exact:true}).count())throw Error("Stale RAG observation");
 await question.fill("self-invocation 자기 호출");
 await page.getByRole("button",{name:"공식 근거 검색"}).click();
 const proxyCard=page.locator("section.card").filter({has:page.getByRole("heading",{name:"Transactional 프록시와 자기 호출",exact:true})});
 await proxyCard.getByRole("button",{name:"실제 동작 검증"}).click();
 await proxyCard.getByText("관찰: external=true, self=false",{exact:true}).waitFor();
 await page.screenshot({path:path.join(output,"grounded-experiment.png"),fullPage:true});
 await page.goto(base+"/learn/#/guided-session");
 await page.getByRole("button",{name:"통합 세션 시작 / 이어가기"}).click();
 await page.getByRole("heading",{name:"진행 중 · 0/8 단계"}).waitFor();
 await page.getByRole("radio",{name:"기본적으로 롤백 대상",exact:true}).check();
 await page.getByRole("radio",{name:"둘 중 하나가 실패하면 둘 다 반영하지 않기 위해",exact:true}).check();
 await page.getByRole("button",{name:"답안 제출",exact:true}).click();
 await page.getByRole("heading",{name:"진행 중 · 1/8 단계"}).waitFor();
 await page.reload();
 await page.getByRole("button",{name:"통합 세션 시작 / 이어가기"}).click();
 await page.getByRole("heading",{name:"진행 중 · 1/8 단계"}).waitFor();
 const reflection=page.getByLabel("직접 정리한 개념 설명 (20~2000자)");
 // Wait for the asynchronous session/history refresh before entering the explanation.
 await reflection.locator("xpath=self::textarea[not(@disabled)]").waitFor();
 const explanation="프록시 호출 경계와 예외 전파를 확인하고 같은 트랜잭션에서 변경이 롤백되는지 검증합니다.";
 if(await reflection.inputValue()!=="")throw Error("Unexpected draft in fresh session");
 await reflection.click();
 if(!await reflection.evaluate(el=>el===document.activeElement))throw Error("Reflection focus lost before typing");
 // ASCII keyboard events and Korean text insertion are separate checks; this does not emulate an IME.
 await reflection.pressSequentially("proxy boundary");
 if(await reflection.inputValue()!=="proxy boundary")throw Error("Guided reflection keyboard input did not survive session hydration");
 await page.getByRole("button",{name:"통합 세션 시작 / 이어가기"}).click();
 await reflection.locator("xpath=self::textarea[not(@disabled)]").waitFor();
 if(await reflection.inputValue()!=="proxy boundary")throw Error("Draft cleared on same-step resume");
 await reflection.fill(explanation);
 if(await reflection.inputValue()!==explanation)throw Error("Guided reflection Korean input did not survive session hydration");
 await page.getByRole("button",{name:"자기 설명 저장"}).click();
 await page.getByRole("heading",{name:"진행 중 · 2/8 단계"}).waitFor();
 if(!await page.getByRole("button",{name:"평가 기록 확인 및 단계 반영"}).isDisabled())throw Error("Missing assessment incorrectly advances guided session");
 await page.screenshot({path:path.join(output,"guided-session.png"),fullPage:true});
 await page.goto(base+"/learn/#/progressive-project");
 await page.getByRole("button",{name:"연속 프로젝트 시작 / 이어가기"}).click();
 await page.getByRole("heading",{name:"진행 중 · 0/4 프로젝트 단계"}).waitFor();
 await page.getByText("해당 버전 및 DB의 새 전체 제출 기록이 없습니다.",{exact:true}).waitFor();
 await page.reload();
 await page.getByRole("button",{name:"연속 프로젝트 시작 / 이어가기"}).click();
 await page.getByRole("heading",{name:"진행 중 · 0/4 프로젝트 단계"}).waitFor();
 await page.getByRole("link",{name:"현재 구현 학습실 열기 →"}).click();
 await page.getByRole("textbox",{name:"ReservationController.java 코드"}).waitFor();
 await page.getByRole("link",{name:"연속 프로젝트로 돌아가기 →"}).waitFor();
 await page.setViewportSize({width:390,height:844});
 await page.goto(base+"/learn/#/home");
 await page.getByText("오늘의 활동 체크 2/4").waitFor();
 await page.getByRole("button",{name:"학습 메뉴 열기"}).click();
 await page.getByRole("navigation",{name:"주 메뉴"}).getByRole("link",{name:"개인 맞춤 기술 면접"}).click();
 await page.getByRole("heading",{name:"개인 맞춤 기술 면접",exact:true}).waitFor();
 await page.getByRole("button",{name:"학습 메뉴 열기"}).waitFor();
 await page.goto(base+"/learn/#/spring-project");
 const projectEditor=page.getByRole("textbox",{name:"ReservationController.java 코드"});await projectEditor.waitFor();
 await projectEditor.fill("// learner draft");await page.getByRole("button",{name:"ReservationService.java",exact:true}).click();await page.getByRole("button",{name:"ReservationController.java",exact:true}).click();
 if(await projectEditor.inputValue()!=="// learner draft")throw Error("Multi-file draft lost");
 if(!await page.getByRole("button",{name:"전체 계약 제출 (10)"}).isDisabled())throw Error("Disabled Spring runner allows submission");
 await page.reload();await projectEditor.waitFor();if(await projectEditor.inputValue()!=="// learner draft")throw Error("Spring draft recovery failed");
 await page.goto(base+"/learn/#/spring-project/seat-cancellation/MYSQL");await projectEditor.waitFor();if(await page.getByLabel("실행 DB").inputValue()!=="MYSQL")throw Error("Wrong engine on review link");if(await page.getByRole("button",{name:"공개 계약 실행 (4)"}).count())throw Error("Transfer exam permits public runs");
 const independentDraft=await projectEditor.inputValue();
 await page.goto(base+"/learn/#/spring-project/seat-cancellation/H2/-");
 await page.getByText(/이 화면의 제출은 연속 프로젝트 훈련/).waitFor();
 await projectEditor.fill("// training only");
 await page.goto(base+"/learn/#/spring-project/seat-cancellation/MYSQL");
 await page.getByText(/독립 응용 시험: 공개 실행/).waitFor();
 if(await projectEditor.inputValue()!==independentDraft)throw Error("Training draft leaked into independent exam");
 await page.goto(base+"/learn/#/spring-project/seat-cancellation/MYSQL/-");
 await page.getByText(/이 화면의 제출은 연속 프로젝트 훈련/).waitFor();
 if(await projectEditor.inputValue()!=="// training only")throw Error("Training draft lost on engine switch");
 await page.goto(base+"/learn/#/spring-project/bundle-reservation/MYSQL");
 await page.getByRole("heading",{name:"두 상품 묶음 예약 API",exact:true}).waitFor();
 if(await projectEditor.inputValue()==="// training only")throw Error("Training draft leaked into bundle exam");
 if(await page.getByText("단계별 힌트").count()||await page.getByRole("button",{name:/공개 계약 실행/}).count())throw Error("Bundle exam permits assistance");
 if(!await page.getByRole("button",{name:"전체 계약 제출 (12)"}).isDisabled())throw Error("Disabled bundle runner allows submission");
 if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Bundle exam mobile overflow");
 // Exercise the actual catalog, replay navigation and scoped review on a narrow viewport.
 for(const [topic,label,answers,node] of [
  ["주문 참조 전달","주문 참조 전달 실험",["order = replace(order);","5:2",...Array(6).fill("다음 참조 상태")],"deep-references"],
  ["주문 조회 오류","주문 조회 오류 실험",["3","참조에 final 추가","주문 ID로 조회","상점과 주문 번호의 쌍"],"deep-equality"],
  ["람다 캡처","람다 캡처 실험",["컴파일 오류","true, false","fixed"],"advanced-functional"]
 ]){
  await page.goto(base+"/learn/#/execution-trace");
  await page.getByRole("navigation",{name:"Java 실습 바로가기"}).getByRole("button",{name:topic,exact:true}).click();
  const lab=page.getByRole("region",{name:label,exact:true});
  for(const answer of answers){
   await lab.getByRole("button",{name:answer,exact:true}).click();
   if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Mobile exercise overflow: "+topic);
  }
  await lab.locator('a[href="#/retention/'+node+'"]').click();
  await page.getByText("선택한 단원 2문항 · 신규 2",{exact:true}).waitFor();
 }
 for(const [route,label,button,count,node] of [
  ["execution-trace","Stream 실행 기록","다음 Stream 기록",5,"advanced-stream"],
  ["execution-trace","동시성 실행 기록","다음 동시성 기록",4,"advanced-concurrency"],
  ["spring/ioc","빈 생명주기 관찰","다음 빈 단계",7,"s-ioc"],
  ["spring/transaction","예약 트랜잭션 관찰","다음 예약 단계",3,"s-transaction"],
  ["mysql/locking","MySQL 잠금 관찰","다음 잠금 단계",6,"m-locking"]
 ]){
  await page.goto(base+"/learn/#/"+route);
  if(route==="execution-trace"){
   const nav=page.getByRole("navigation",{name:"Java 실습 바로가기"});
   const topic=node==="advanced-stream"?"Stream과 반복문":"동시성";
   await nav.getByRole("button",{name:topic,exact:true}).click();
   if(!await page.locator(".trace-chapter:focus").count())throw Error("Missing chapter focus");
  }
  const lab=page.getByRole("region",{name:label,exact:true});
  await lab.waitFor();
  const next=lab.getByRole("button",{name:button,exact:true});
  for(let i=0;i<count;i++)await next.click();
  if(!await next.isDisabled())throw Error("Unexpected trace length: "+label);
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Mobile trace overflow: "+label);
  await lab.locator('a[href="#/retention/'+node+'"]').click();
  await page.getByText("선택한 단원 2문항 · 신규 2",{exact:true}).waitFor();
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Mobile review overflow: "+node);
 }
 await page.goto(base+"/learn/#/spring/transaction");
 const propagation=page.getByRole("region",{name:"트랜잭션 전파 실험"});
 for(const [path,catchState,final] of [
  ["REQUIRED","B 4 · rollbackOnly true","5 / 5"],
  ["REQUIRES_NEW","B 5 · rollbackOnly false","4 / 5"],
  ["SELF","B 4 · rollbackOnly false","4 / 4"]
 ]){
  await propagation.getByLabel("호출 경로").selectOption(path);
  await propagation.getByRole("button",{name:catchState,exact:true}).click();
  await propagation.getByRole("button",{name:final,exact:true}).click();
  await propagation.getByText("예측 일치 · 최종 A / B = "+final,{exact:true}).waitFor();
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Propagation overflow: "+path);
 }
 await page.goto(base+"/learn/#/mysql/join");
 const joinLab=page.getByRole("region",{name:"결제 집계 오류 실험"});
 await joinLab.getByRole("button",{name:"OR로 NULL 허용"}).click();
 await joinLab.getByRole("combobox").nth(0).selectOption("행 없음");
 await joinLab.getByRole("combobox").nth(1).selectOption("0건");
 await joinLab.getByText("조회 기록과 대조").click();
 await joinLab.getByText("예측 일치 2/2 · 요구사항 미충족").waitFor();
 if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Join comparison overflow");
 const joinEditor=page.locator("#mysql-sql");
 const beforePractice=await joinEditor.inputValue();
 await joinLab.getByRole("button",{name:"ON으로 옮기고 COUNT(p.id)"}).click();
 for(const field of await joinLab.getByRole("combobox").all())await field.selectOption("0건");
 await joinLab.getByText("조회 기록과 대조").click();
 await joinLab.getByText("상품별 주문 ID 직접 조회하기").click();
 if(!await joinEditor.evaluate(el=>el===document.activeElement)||await joinEditor.inputValue()!==beforePractice)throw Error("Join exercise handoff lost focus or replaced SQL");
 await page.goto(base+"/learn/#/mysql/index");
 const plans=page.getByRole("region",{name:"복합 인덱스 실행 계획 비교"});
 await plans.getByRole("button",{name:"수량만",exact:true}).click();
 await plans.getByRole("button",{name:"index · 전체 인덱스 스캔",exact:true}).click();
 await plans.getByText("예측 일치 · type = index",{exact:true}).waitFor();
 await plans.getByRole("button",{name:"별도로 실행한 SELECT 결과 보기"}).click();
 await plans.getByText(/반환 id = 1, 2/).waitFor();
 if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Index plan overflow");
 // Exercise an actual two-card self-review on the disposable DB without AI.
 await page.goto(base+"/learn/#/retention/deep-equality");
 await page.getByText("선택한 단원 2문항 · 신규 2",{exact:true}).waitFor();
 await page.getByRole("button",{name:"인출 시험 시작"}).click();
 let examples=0;
 for(const rating of ["다시 학습","어려웠음"]){
  await page.getByLabel("자료 없이 답안 작성").waitFor();
  examples+=await page.getByLabel("예측할 Java 코드").filter({hasText:"record Sku"}).count();
  await page.getByLabel("자료 없이 답안 작성").fill("고정 브라우저 검사 답안");
  await page.getByRole("button",{name:"답안 제출 후 해설 보기"}).click();
  await page.getByRole("button",{name:rating,exact:true}).click();
 }
 await page.getByRole("heading",{name:"시험 완료"}).waitFor();
 if(examples!==1)throw Error("Expected the Java example only on the recall card");
 const summaries=page.locator("summary").filter({hasText:/자기평가 · 다음 복습 \d{4}-\d{2}-\d{2}/});
 if(await summaries.count()!==2)throw Error("Missing review origin or date");
 if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Review summary overflow");
 await page.getByRole("button",{name:"시험 목록으로"}).click();
 const startReview=page.getByRole("button",{name:"인출 시험 시작"});
 await page.getByText(/현재 조건으로 시작할 문항이 없습니다/).waitFor();
 if(!await startReview.isDisabled())throw Error("Premature mixed review enabled");
 await page.getByRole("button",{name:"어려웠던 문항으로 전환"}).click();
 await page.getByText(/선택 조건에 맞는 문항 2개 · 이번 시험 2개/).waitFor();
 if(!await startReview.isEnabled())throw Error("Immediate retry unavailable");
 await page.goto(base+"/learn/#/insights");
 await page.getByRole("button",{name:"Java 오류 기록 분석"}).click();
 await page.getByText("아직 비교할 전체 제출 기록이 없습니다.").waitFor();
 await page.goto(base+"/learn/#/blank-exam");
 await page.getByRole("combobox",{name:"시험 문제",exact:true}).selectOption("api-rate-limit");
 await page.getByText("제출 전 직접 테스트하기").click();
 await page.getByLabel("백지 코드",{exact:true}).fill("public class Main {}");
 if(!await page.getByText("내 코드 격리 실행").isDisabled())throw Error("Practice enabled without a sandbox");
 await page.getByLabel("내 테스트 입력").fill("1 1 1\n0 A");
 await page.getByRole("combobox",{name:"시험 문제",exact:true}).selectOption("stock");
 if(await page.getByLabel("내 테스트 입력").inputValue())throw Error("Practice input leaked across tasks");
 for(const route of ["home","guided-session","progressive-project","insights","books","spring","spring-project","mysql","mysql-lab","performance","grounded","adaptive-path","practice","reviews-all","retention","blank-exam","project-lab","experts","interview","history","review","setup"]){
  await page.goto(base+"/learn/#/"+route);
  await page.locator('nav a[aria-current="page"][href="#/'+route+'"]').waitFor({state:"attached"});
  await page.locator("main").getByRole("heading").first().waitFor();
  await page.waitForLoadState("networkidle");
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth+1))throw Error("Mobile overflow: "+route);
 }
 await page.goto(base+"/learn/#/home");await page.getByText("오늘의 활동 체크 2/4").waitFor();
 await page.screenshot({path:path.join(output,"home-mobile.png"),fullPage:true});
 if(errors.length||failed.length)throw Error([...errors,...failed].join("\n"));
 console.log("Live browser: actual Spring/H2 daily plan persistence, two-stage interview, unified review and mobile navigation passed.");
}catch(e){
 if(page){console.error("Browser location:",page.url(),"visible text:",(await page.locator("body").innerText().catch(()=>"" )).slice(0,1200));await page.screenshot({path:path.join(output,"failure.png"),fullPage:true}).catch(()=>{});}
 console.error("Spring log tail:",log.slice(-4000));throw e;
}finally{
 if(browser)await browser.close();
 server.kill("SIGTERM");
 await writeFile(path.join(output,"spring.log"),log);
}
