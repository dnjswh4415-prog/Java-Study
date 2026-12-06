# 통합 릴리스 검증 및 남은 과제
## 검증 기준
#36 최신 f7ff09a의 전체 CI는 성공. #37은 UI, 실제 브라우저 HTTP, 출력 폭주 보완을 포함한 새 통합 PR이며 해당 HEAD의 CI가 별도로 성공해야 Main에 병합한다. 최신 CI와 실제 PC 검증을 구분한다. 학생용 로컬 학습 앱을 공개하지 않는다.

## 실제 PC / Ollama / GPU
Java 21, Maven, Docker(선택), Python 3.11+, Ollama(선택). 기존 DB 백업 우선.
```powershell
ollama pull qwen3:4b
ollama pull bge-m3
$env:LOCAL_AI_ENABLED="true"
$env:RAG_EMBED_ENABLED="true"
$env:OLLAMA_MODEL="qwen3:4b"
mvn spring-boot:run
```
다른 터미널에서 기본 환경 점검만:
```powershell
python scripts/verification/check_release_local.py --out target/release-env
```
고정 질문 실제 모델 평가를 실행할 때만 동의:
```powershell
python scripts/verification/check_release_local.py --out target/release-local --ack-local-transfer
```
GPU 샘플(name/VRAM/사용률), 설치 모델, 연결성, RAG 키워드/혼합 검색, 근거 연결 및 전문가 의견을 기록. 기존 평가 스크립트와 일일 예산 사용. 각 결과의 HTTP 성공/실패, 실제 HYBRID 여부, 출처 적합성 및 답변 사실성을 CSV로 직접 검토한다. 0번의 성공이거나 예산 초과를 품질 통과로 해석하지 않는다. 로컬 모델이 cloud 이름이 아니더라도 설치한 모델의 출처와 로컬 실행 여부는 직접 확인해야 한다.

## 외부 모델 / 학교 Multi AI
직접 발급받은 OPENAI_API_KEY, OPENAI_MODEL, ANTHROPIC_API_KEY, ANTHROPIC_MODEL 환경변수를 **앱 실행 프로세스**에 설정(키를 채팅·Git에 넣지 않음). 유료 요청을 명시적으로 승인한 경우에만:
```powershell
python scripts/verification/check_release_local.py --out target/release-cloud --ack-paid-cloud
```
하나의 고정 질문에 최대 두 실제 모델 호출. 기존 기능별 및 통합 예산 적용. 실측 응답이 없으면 미검증. 학교 플랫폼은 https://ai.hknu.ac.kr/ 및 공식 공지 확인; 개인 앱 호출 API endpoint, 인증 방법, 모델 목록, 크레딧 환산, 사용 범위에 대한 학교의 공식 계약 확인 전 연동 금지. 브라우저 로그인 토큰/세션 재사용 또는 비공개 API 추측 금지.

## Toss 테스트 결제 / 웹훅
Commerce API는 독립 로컬 실습 서버. 공식 테스트 시크릿 키 및 테스트 결제창 인증 필요. 승인, 실패 후 조회, 전액 취소, 취소 조회를 해당 주문·금액·식별자와 DB 상태로 비교. 실제 운영 키는 거부. [실습 API](../labs/commerce-api/README.md). 공식 문서 https://docs.tosspayments.com/reference/using-api/webhook-events 및 https://docs.tosspayments.com/guides/v2/webhook . 공개 HTTPS 수신 주소와 실제 상점 인증 계약이 없으며, 서명 적용 범위/규격은 가입한 상품 및 최신 공식 계약을 확인할 것. 관리자 인증 로컬 이벤트 재현은 운영 웹훅 인증/수신을 대체하지 않는다. 운영 환경에는 전용 수신 서버, 신뢰 가능한 인증 및 PG 재조회, 중복 ID 저장, 재시도/관찰, 부분 환불/재고 보상, 보안 테스트 필요.

## 학습 효과와 제품 감사
- 49개 단원, 55개 면접, 62개 근거 카드. 단원별 목표/기초/반례가 있지만 교재 깊이와 완전히 새로운 변형 문제에 대한 학습 효과는 검증하지 않음.
- 현재 Java/H2 자동 채점, MySQL SQL 실행, Spring 전문 학습실의 예측 문제/독립 프로젝트 계약 테스트를 구분. Spring 제출 코드 전체를 브라우저에서 자동 채점하지 않음.
- RAG의 형식/출처 ID 검사는 문장 의미의 사실성 보장이 아님. 실제 모델/검색 독립 평가와 사람이 검토한 채점 루브릭 필요.
- BFS는 설계된 선수 관계와 검증한 개인 관계. 장기 학습 계획과 실제 전이 성과를 연결하는 평가 필요.
- 일일 계획은 고정 4단계, 수동 완료. 여러 선수 개념 순회/진도 변화에 따른 안전한 재계획, 중도 이탈/복귀, 시간 제한 없는 장기 진척을 추가 검토.
- 통합 UI는 React 작업공간의 메뉴/공통 컨트롤 중심. 기존 HTML 페이지, 전체 화면 접근성/UX 수동 검토는 별도.
- 버전별 SQL 마이그레이션·원본 보존 업그레이드 테스트, 로컬 네트워크/CSRF 위협 모델, Docker 격리 강화는 장기 과제.
- 성장률은 읽기/자기평가/실제 코딩을 혼합하지 않는다. 사전·사후 동일 난이도 미노출 과제와 지연 인출/전이 테스트를 설계한 뒤 실제 결과를 비교.
