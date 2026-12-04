# 사용자 PC 실사용 점검 — 미실행 체크리스트

이 문서는 **사용자 PC에서 직접 수행할 절차**입니다. CI 통과는 RAM 32GB·RTX 4060 환경의 속도, Docker/Chrome/Ollama 설치, H2 기존 데이터 보존을 증명하지 않습니다.

## 1. 사전 준비와 백업

- Java 21, Maven, 여유 디스크 공간을 확인합니다. GitHub `main`을 최신 상태로 가져옵니다. Ollama/격리 채점은 선택 기능입니다.
- 기존 앱을 **완전히 종료한 뒤**, 실행 폴더의 `study-coach-db.mv.db`를 다른 안전한 폴더에 복사합니다. 잠금 파일이 남아 있거나 앱이 실행 중이라면 복사하지 마세요. DB에 기록이 없다면 새 DB부터 시작할 수 있습니다.
- Windows PowerShell 예: `Copy-Item .\study-coach-db.mv.db .\study-coach-db.before-upgrade.mv.db`; macOS/Linux 예: `cp study-coach-db.mv.db study-coach-db.before-upgrade.mv.db`. 복사본 크기가 0이 아닌지 확인합니다. 소스·비밀번호·키는 공유하지 마세요.
- 이번 앱은 `CREATE TABLE IF NOT EXISTS`와 시작 시 시드 데이터 MERGE를 사용합니다. Flyway 같은 순차 마이그레이션과 자동 롤백은 **아직 없으므로** 실제 DB가 중요한 경우 백업 후 업그레이드하세요. 복원 시에는 앱을 종료하고 새 DB 파일을 보존한 뒤 백업 사본으로 교체합니다.

## 2. 자동 테스트와 핵심 기능

- 프로젝트 루트에서 `mvn test`를 실행하고 0 종료 코드를 확인합니다. `mvn spring-boot:run`으로 실행한 뒤 `http://127.0.0.1:8080/`을 열어 기존 기록이 남았는지 확인합니다.
- `http://127.0.0.1:8080/diagnostic.html`: 진단을 시작하고, 제출 전 정답이 표시되지 않는지 확인합니다. 새 전용 문제에서 Java·Spring·DB가 각 1개인지, 제출 뒤 기록을 다시 열 수 있는지 확인합니다. 이미 제출한 시험을 재채점하지 않습니다.
- `http://127.0.0.1:8080/learning-path.html`: 연습 문제 15개, 공식 근거 네 건의 일부 검색, 개념 102에서 다음 단계 경로가 나오는지 확인합니다. RAG와 BFS는 작은 시제품입니다.

## 3. 로컬 AI와 선택적 실행 환경

- 비용 없이 평가하려면 Ollama 설치 후 `ollama pull qwen3:4b`, 로컬 앱에 `LOCAL_AI_ENABLED=true`로 실행합니다. 공식 문서 검색은 AI 없이 가능하지만 설명 생성은 Ollama가 필요합니다. PC에서 `ollama ps`로 모델 상태를 확인하고, NVIDIA 도구가 설치되어 있다면 `nvidia-smi`로 여유 VRAM을 확인하세요. 처리 속도·정확도는 실제 질문 몇 개와 정답 근거를 직접 비교하세요.
- `http://127.0.0.1:8080/local-tutor.html`에서 한 번 풀이 후 보충 해설을 요청하고, `learning-path.html`에서 근거 검색→선택적 로컬 설명을 시험합니다. Ollama가 꺼져 있을 때 유료 GPT/Claude API 호출로 바뀌지 않아야 합니다.
- Java/SQL 격리 자동 채점은 Docker 이미지·설정이 필요한 별도 선택 기능입니다. 기존 README의 이미지 준비 및 컨테이너 스모크 단계를 따르세요. Docker 격리를 완전한 보안 경계로 간주하지 마세요.

## 4. 배포 전 확인

- 로컬 단일 사용자 용도에만 두고 `127.0.0.1` 바인딩을 유지하세요. 인증이 없어 같은 PC의 다른 프로그램은 API에 접근할 수 있습니다. 공개 서비스화에는 인증·권한·비밀 관리·별도 격리 설계가 먼저 필요합니다.
- 실제 검증 결과(운영체제, Java 버전, Ollama 모델/속도, CPU/GPU 점유, 테스트 실패 로그에서 비밀 제거한 내용)를 기록해 다음 개선에 쓰세요. 사용자 PC 직접 시험이 끝나기 전에는 ‘실환경 검증 완료’로 표시하지 않습니다.
