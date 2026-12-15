# 개념에서 코드로 — React 학습 워크벤치

## 무엇을 바꾸었나
기능별 HTML 모음이 아니라 개념 찾아 읽기 → 직접 코드 작성 → 예제 실행 → 전체 제출 → 힌트·관련 개념 재확인 → 이력·복습을 연결합니다. 새 기본 주소는 http://127.0.0.1:8080/learn/ 입니다. `/`도 새 화면으로 이동합니다. 기존 화면은 `/index.html`, 기존 인출·진단·공식문서 페이지도 보존합니다.

## 이번 범위와 미완료
- React/TypeScript, CodeMirror 코드 에디터, 반응형 읽기·코딩 화면.
- Java 4장(문자열 비교/null/List/예외), SQL 2장(GROUP BY/HAVING), 각 연결 코딩 1문제. 총 6장·6문제·21개 공개/비공개 테스트. 전체 Java/Spring/DB 과정이 아닙니다.
- 제목·본문 키워드 검색. 의미 검색이 아닙니다.
- 코드를 유지한 채 왼쪽 패널에서 관련 개념과 단계별 편집 힌트 확인. AI의 코드별 분석은 아닙니다.
- AI 없이 읽기·작성·초안 저장. 실제 실행은 별도 Docker 준비가 필요합니다.
- Spring 개념서/프로젝트 단위 채점, 사용자 정의 입력 실행, 코드별 AI 질문, 대규모 문제은행·장기 학습 효과는 이번 범위 밖입니다.

## 업데이트·실행
1. 실행 중인 앱과 DB 도구 연결을 모두 종료합니다.
2. 기존 study-coach-db.mv.db를 다른 안전한 폴더로 복사합니다. 원본을 삭제하지 않습니다.
3. 변경 소스를 받은 뒤 IntelliJ에서 Maven 프로젝트를 다시 불러오고 JDK/Runner 21을 선택합니다.
4. Run Anything(Ctrl 두 번)에서 `mvn generate-resources`를 한 번 실행합니다. Maven이 프로젝트용 Node/npm과 의존성을 준비합니다. 최초 인터넷 연결·디스크 공간이 필요합니다. 시스템 Node 설치는 필수가 아닙니다.
5. StudyCoachApplication의 main 옆 ▶로 실행합니다. Working directory는 pom.xml이 있는 프로젝트 루트로 유지합니다.
6. http://127.0.0.1:8080/learn/ 에 접속합니다. clean 또는 프런트 수정 뒤에는 4단계를 다시 합니다. `mvn spring-boot:run`은 필요한 빌드 단계를 함께 실행합니다.

## 실제 코드 실행
Docker Desktop의 Linux 컨테이너 엔진을 켭니다. 루트에서 다음을 실행합니다.

```text
mvn dependency:copy-dependencies -DincludeArtifactIds=h2 -DincludeScope=runtime -DoutputDirectory=grader-image/lib
docker build -t java-study-judge:0.6.0 -t java-study-judge:trace-1 grader-image
```

앱을 종료하고 IntelliJ Run → Edit Configurations → Environment variables에 `GRADER_ENABLED=true`를 추가한 뒤 한 번만 다시 실행합니다. UI의 ON 표시는 설정값일 뿐 Docker 정상 동작 확인 결과가 아닙니다. 컨테이너 없이는 서버 JVM에서 대체 실행하지 않습니다. SQL 엔진은 H2이며 PostgreSQL이 아닙니다. 인증 없는 단일 사용자 로컬 앱이므로 인터넷 공개·신뢰하지 않는 타인의 코드 실행을 금지합니다. 컨테이너는 완전한 보안 경계가 아닙니다.

## 기록의 의미
- 브라우저 복구본은 임시입니다. 초안 DB 저장 버튼으로 보관합니다. 다른 탭의 오래된 버전은 409로 거부하고 자동 덮어쓰지 않습니다.
- 예제 실행은 이력 미저장. 전체 제출은 당시 문제 JSON·코드·결과를 보존합니다.
- 실행 인프라 실패는 오답 기록을 만들지 않습니다. 컴파일/시간 초과/출력 불일치는 제출 결과로 남습니다.
- 복습은 통과 2일 뒤/미통과 1일 뒤 단순 규칙. 기한 전 반복으로 기존 날짜를 뒤로 밀지 않습니다.
- 읽기 표시·테스트 통과는 숙련도나 향상 증거가 아닙니다. 기존 객관식·인출 점수와 합산하지 않습니다.
- 기존 테이블은 수정하지 않고 workbench_* 네 테이블만 추가합니다. 실제 사용자 DB 백업·복원 결과는 CI 임시 DB 검사와 구분해야 합니다.

## 다음 개발 우선순위
1. 사용자 PC에서 새 학습 흐름과 Docker 채점·재시작 기록 보존 확인, UI 불편 수정.
2. Java 기초부터 학습 순서를 재정리하고 장별 기초/수정/응용 문제 확장. 단순 개수 목표보다 참고 풀이와 오답 변형 검증 우선.
3. Spring 개념서와 프로젝트 실습 연결. Java 단일 파일 채점과 프로젝트 단위 테스트를 구분.
4. 사용자가 선택한 코드·실행 결과에 한정한 선택적 AI 질문. 크레딧 만료 후에도 핵심 자료·테스트·학습 기록 사용 가능 유지.

## 검증
`npm test`는 React 상호작용·API 실패/복구 계약, `mvn test`는 Java API·DB·기존 회귀 검사입니다. `GRADER_SMOKE=true mvn -Dtest=DockerSandboxSmokeTest,WorkbenchDockerSmokeTest test`는 이미지를 준비한 환경에서 실제 컨테이너를 사용합니다. CI 성공은 사용자 Windows/Chrome/Docker/기존 H2 파일에서의 사용 성공과 다릅니다. 구체적인 실행 결과는 PR CI 기록을 확인하세요.

### 직접 작성한 Java 코드 추적

코딩 연습에서 Java 문제를 선택한 뒤 ‘내 코드의 변수와 호출 스택 추적’을 연다. 공개 예제 하나를 선택하고 ‘격리 추적 실행’을 누른다. [관찰 범위와 검증 방법](JAVA_LEARNER_TRACE.md)을 먼저 확인한다.
