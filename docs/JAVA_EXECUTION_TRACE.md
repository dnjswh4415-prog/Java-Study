# Java execution trace learning (#55)

## Goal
Read source in execution order, not only definitions: declared type vs runtime type, overload resolution, virtual dispatch, explicit super invocation, call frames and return.

## How to use
- Open **코드 실행 흐름** in the main learning navigation, or the deep-dispatch Java lesson.
- Choose overload, override, or super. Step forward/back, reset, or play/pause at one of three speeds.
- Green + current marker = actual recorded breakpoint before executing its statement. Blue + waiting marker = suspended caller at a call expression. Stack is top-first. Current-frame visible locals come from JDI (object references show class, strings show contents); caller locals and library frames are not displayed.
- Predict the next marked location, check it, and expand the explanation. Replay results are not scores.
- Final stdout is shown only after recorded normal process exit.

## Reproducible evidence
The fixed DispatchDemo.java uses separate source lines for call, return and next caller statement. TraceProbe launches this fixed class using Java Debug Interface, installs breakpoints at marked executable lines, records actual frame/method/line and local data, then collects actual stdout. No user-supplied source/arguments are exposed to a new server endpoint.
Run from repo root with JDK 21 and Python 3:
```
python scripts/verification/verify_java_execution_trace.py
```
The script compiles with debug info in a temporary directory, compares full snapshots and source against the bundled JSON, and separately checks non-debug normal execution. Java CI includes this step. The browser replays the recorded data locally and never invokes a debugger, Docker, a model, or the network.

## Boundaries
This is not a general-purpose step debugger: breakpoints cover marked statements, not every instruction. Constructor internals, conditions, framework calls and JVM/library frames are not represented. A suspended call line is not necessarily re-executed on return. Current variables are before that line's execution; the newly assigned value appears at the next relevant breakpoint. Explanations are authored learning material; trace positions/stacks/values/stdout are observed for these fixed examples.
No Main changes, learner DB/schema changes or AI usage. Existing learning functions retained. Future work: more curated scenarios (constructors, this, static dispatch, recursion, exceptions, Java collections, Spring proxies), and separately sandboxed actual learner-source debugging with strict bounds. Do not claim general debugging or measured learning gains from this feature.

## 모바일에서 호출과 반환 추적하기

기준은 #102의 `e10ce2d`, 작업 브랜치는 `feat/trace-feedback`이다. 변경 전 390×850 Chromium에서 super 예제의 다섯 번째 중단점은 조작 버튼부터 스택 끝까지 1,069px가 필요했다.

1. 실행 흐름의 메서드 호출에서 super 예제를 고르고 ‘코드와 호출 스택 함께 보기’를 누른다. 위쪽의 초록 줄에서 멈춘 상태와 아래쪽의 대기 중인 호출자를 함께 읽는다. 생성자와 제어 흐름에서도 같은 버튼을 제공한다.
2. 부모 메서드가 반환하면 어디로 갈지 선택한 뒤 확인한다. 선택한 줄과 현재 호출에 따라 오버로딩, 오버라이딩, super, 실행 순서, 반환 순서 중 다시 확인할 규칙을 제시한다. 오답 하나로 학습자의 이해 수준을 확정하지 않는다.
3. 부모에서 자식으로 돌아오면 자식의 17줄과 18줄을 비교한다. 지역 변수는 이 고정 예제에서 같은 호출의 직전 기록과 비교한다. 새 프레임의 value와 호출자의 value를 섞지 않는다. 미관찰은 null이 아니다.

`TraceControls.tsx`, `JavaExecutionTrace.tsx`, `ControlFlowTrace.tsx`, `ConstructorTrace.tsx`, `style.css`가 화면을 구성한다. `browser-smoke.mjs`는 실제 브라우저에서 현재 코드가 소스 창 안에 있고 마지막 호출 프레임까지 가로 넘침 없이 보이는지 검사한다. 모든 기기나 글자 확대 설정에 대한 보장은 없다.

### 검증 기록

학습 가치, 백엔드 관련성, 안정성, 유지보수, 비용 효율 순으로 모바일 실행 추적과 예측 피드백은 9/8/9/8/9, JUnit 검출은 9/10/8/8/6으로 추정했다. 가중치 30/25/20/15/10에서 각각 8.60, 8.60점이다. 앞선 화면 측정과 기존 평가의 상태 검증 누락을 근거로 두 작업을 함께 진행했다.

- 변경 전 관련 Vitest 14건, 통합 후 `npm test -- --maxWorkers=3 --minWorkers=1` 47개 파일 190건 통과. `npm run build`와 엔지니어링 단위 테스트 20건 통과.
- `python -B scripts/verification/verify_java_execution_trace.py`의 Java 21 실행 대조 21건 통과.
- 시스템 Chromium과 모의 API에서 390×850 조작 버튼부터 스택 끝까지 super 566px, 생성자 652px, 재귀 570px였다. Spring과 임시 H2를 사용한 라이브 검사도 통과했다. 기존 JAR에 이번 빌드의 target/classes를 우선 로드했다.
- 독립 검토 후 다른 분기의 출력 줄을 선택지로 제공하던 문제를 고쳤고 재귀 검사를 추가했다. 프런트엔드와 실행기 검증을 분리했다. 원격 CI는 PR에서 확인한다.
- 실제 이해도 변화는 미측정이다. 다음에는 같은 개념의 다른 코드에서 힌트 없이 정답을 맞히는지 지연 인출로 확인한다.
