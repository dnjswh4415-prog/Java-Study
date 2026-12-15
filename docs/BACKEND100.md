# 백엔드 100문항 답변 비교

현재 비교 자료는 기존 인출·응용 카드 98개와 주문·결제 면접 질문 2개로 구성한다. Java 52개, Spring 20개, MySQL 22개, H2 4개, 프로젝트 2개다. 원래 문제를 수정하지 않는다. 기존 model-benchmark의 근거 판정 36건과 다른 평가다.

## 절차

로컬에서 다음 명령으로 정답이 빠진 공통 질문을 만든다. 같은 prompt를 새 대화에 한 문제씩 제공하고 모델과 버전, 수집 일시, 응답 출처를 구분한다. 유료 호출을 자동으로 실행하지 않는다.

```sh
python scripts/verification/backend100.py > target/questions.json
python scripts/verification/backend100.py --observations target/reviewed.json
```

검토자는 모델명을 가리고 원래 카드의 reference와 함께 각 응답을 읽는다. 기술적으로 정확한지(correct), 초보자도 순서를 따라갈 수 있는지(beginner_clear), 실행 가능한 확인 방법이 있는지(actionable), 실패 경계나 반례를 정확히 다루는지(boundary)를 각각 참 또는 거짓으로 기록한다. 검토하지 않은 문항은 행을 만들지 않는다. 모델명을 복원한 뒤 reviewed.json에 아래 구조의 객체 배열을 둔다. 형식 예시는 실제 측정값이 아니다.

```json
[{"provider":"OLLAMA","version":"실제 모델 태그","evidence":"로컬 실행 기록 ID와 날짜","id":"질문 ID","prompt_sha256":"질문 파일의 해시","answer":"응답 원문","correct":true,"beginner_clear":true,"actionable":false,"boundary":false}]
```

provider는 OLLAMA, CLAUDE, CHATGPT 중 하나다. 버전은 각 실행에서 확인한 모델 식별자를 쓰며 다른 버전을 합치지 않는다. ChatGPT 6.0~6.2는 사용자가 요청한 모델 버전 범위다. 서비스 이름만으로 버전을 추정하지 않는다. 원문, 키와 개인정보는 커밋하지 않는다.

## 해석

공통 문항만 짝지어 항목별 충족 건수를 비교한다. 공통 응답이 없을 때 null로 표시한다. 100개 미만은 부분 비교다. 입력 출처의 진위는 도구가 인증하지 못한다. 동일한 조건에서 확인된 버전별 근거를 확보한 뒤 정확성과 초보자 설명 품질을 먼저 비교한다. 로컬 모델이 목표에 미달할 때 ChatGPT 우선을 권장하며 외부 전송, 요금과 동의는 별도로 확인한다.

이번 실행에서는 Ollama 서버가 응답하지 않았으며 실제 세 모델의 답변 자료를 확보하지 못했다. 실측 품질, 지연, 비용, 학습 효과는 모두 미측정이다. 자동 전환과 별도 유료 API 호출은 하지 않았다. python -B -m unittest discover -s scripts/verification/tests -v로 32건이 통과했다. 형식과 비교 계산은 합성 자료를 사용해 검증했다.
