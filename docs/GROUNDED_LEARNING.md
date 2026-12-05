# 9차 공식 근거 학습실
/learn/#/grounded. 16개의 편집 요약 카드(6 Java SE21, 4 Spring Framework 6.2, 6 MySQL 8.4)와 공식 URL·버전 계열·확인일을 저장한다. 2026-12-05 공식 문서를 확인해 작성한 한국어 요약이며 원문 직인용이나 문서 전체 사본이 아니다. 기존 V3 PostgreSQL 발췌와 회귀 평가를 유지한다. 새 검색은 명시 영역 필터, NFKC/대소문자/어휘 별칭, 영문 경계, 규칙 기반 범위 제한, 상위 3개를 사용한다. 임베딩·형태소·의미적 검색은 아니다. 일부 복합/의역 질문에서 누락 또는 과잉 매칭할 수 있다. 근거 0건/범위 밖이면 모델 호출 금지. 사용자가 명시 동의한 경우만 1회 로컬 Ollama 호출. 서버가 검색을 재실행하고 corpus 버전을 검사한다. 답변의 sourceId가 검색 결과에 있고 support가 제공한 한국어 요약의 실제 부분 문자열인지 검사한다. 출처 연결 확인은 주장의 의미적 뒷받침과 정확성을 입증하지 않는다. 학습 이유·실습 제안·한계는 AI 제안으로 표시한다. 질문/답변을 DB에 저장하지 않는다. 새 학습실은 기존 AI 코드 코치와 독립적으로 사용한다.
테스트는 실제 새 검색 서비스, 다른 엔진/버전 배제, Qualifier 기존 의역 누락 사례, 없는 근거 거부, 위조 ID/문자열 거부, React 명시 동의를 검사한다. 자체 작성 회귀이며 독립 전문가 평가가 아니다. 기존 V3의 N02 누락은 이전 엔진에 남아 있으며 새 검색실에서 해당 표현을 다룬다. 로컬 실제 모델의 정확성은 scripts/verification/check_grounded_local.py와 사람의 검토로 확인한다. 사용자의 PC 자체를 원격 검증하지 않는다.

PC 환경 점검: 앱과 Docker 및 Ollama를 준비한 후 `python scripts/verification/check_local_environment.py --out target/local-check.json --model qwen3:4b`. 명령/이미지/모델 목록 및 loopback API 상태를 조회할 뿐 추론·DB 변경을 하지 않습니다. 실제 질문 평가는 `python scripts/verification/check_grounded_local.py --out target/local-rag-check --ack-local-transfer` (고정 질문 6개, 최대 5회 모델 호출). observations.json과 human-review.csv를 검토하세요. 모델 설치 여부·JSON 형식 통과가 답변 정확성이나 교육 효과를 입증하지 않습니다. 이전 결과 덮어쓰기 없음.

## 9차 보완
공식 문서 요약 9개 추가(총 25). /grounded/hybrid/search는 범위 제한 후 명시 동의 시 로컬 bge-m3:latest에 질문 및 해당 분야 자료를 한 번 배치 임베딩한다. 고정 loopback, 프록시/리디렉션 없음, 시간 제한, 응답 검사. 별도 활성화 RAG_EMBED_ENABLED=true, `ollama pull bge-m3`. 코사인 유사도 0.62는 초기 실험값이고 키워드 일치에 0.20 순위 가산. 실제 의미 정확성 평가는 별도. 모델/서버 사용 불가 시 키워드 결과로 명시적 폴백. 질의/벡터를 저장하지 않는다. 의미 후보는 생성형 AI 호출을 자동으로 허용하지 않는다. 사용자가 원자료를 확인하거나 기본 검색을 다시 실행한다. 기존 AI 해석은 접힌 미검증 영역에 표시하고 원자료 요약을 먼저 표시한다. 공식 출처 요약은 편집 내용이며 원문 전체나 모든 주장에 대한 사실 인증이 아니다. 실제 로컬 임베딩 품질 미검증, 모의 벡터 순위 테스트와 실제 모델 평가를 구분한다.

현재 기본 검색 corpusVersion은 grounded-v2입니다. 기존 응답의 버전으로 설명을 요청하면 409이므로 다시 검색해야 합니다.

로컬 실제 임베딩 평가: `python scripts/verification/check_hybrid_local.py --out target/local-hybrid-check --ack-local-transfer`. 12개 개발 질문의 키워드/혼합 top-3, 실제 HYBRID 실행 수, 폴백 및 부정 질문 후보 반환을 따로 기록한다. 생성형 모델은 호출하지 않는다. 검색 적합도는 human-review.csv로 확인한다. 개발 질문의 기대 ID 적중률은 독립 평가나 사실 정확성의 측정이 아니다. 기존 check_grounded_local.py는 생성 답변 평가에 별도로 사용한다.

## 11차 준비: 전 단원 근거 연결
52개 편집 요약, 49개 그래프 단원 전부에 하나 이상의 근거 연결. H2는 별도 공식 문서 영역, MySQL과 혼용하지 않는다. 기존 Java/Spring/MySQL 카드 유지. 단원 연결은 전체 세부 사항을 완전하게 검증했다는 뜻이 아니다. 요약은 편집 자료이며 공식 원문의 직인용이 아니다. corpus grounded-v3로 변경. 실제 임베딩 품질은 로컬 평가 필요.
