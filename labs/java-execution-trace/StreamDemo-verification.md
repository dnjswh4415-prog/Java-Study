# Stream 실행 관찰

2026-12-14: OpenJDK 21.0.12.1 격리 컨테이너에서 저장소 예제와 동일한 로직을 재작성하여 javac 및 세 모드 실행 성공. 원본 파일 자체의 바이트 동일성은 검증하지 않음.

| 모드 | 관찰된 순서 | 결과 |
|---|---|---|
| first | ready, terminal, filter(1)=false, filter(2)=true, map(2)=20 | 20 |
| all | ready, terminal, filter(1)=false, filter(2)=true, map(2)=20, filter(3)=false, filter(4)=true, map(4)=40, filter(5)=false | [20, 40] |
| loop | terminal, filter(1)=false, filter(2)=true, map(2)=20 | 20 |

ready 이전에는 filter/map 호출 없음. findFirst는 이 순차 스트림에서 첫 결과 이후 중단. 병렬 스트림의 호출 순서나 성능을 보장하지 않음. 일반 반복문도 조기 반환 가능. 시간 측정 없음.

다음: 원본 소스 그대로 실행하는 재현 테스트, React 단계별 표시 및 예측 문제, 기존 메뉴 연동, CI 회귀 검증. Main/DB/AI 변경 없음. #56~58 기존 CI 성공 확인, 신규 브랜치 CI 미확인.

## 원본 재검증과 화면 연결 (2026-12-14)

OpenJDK 21.0.13에서 원본을 임시 디렉터리에 컴파일했다. 위 세 모드 출력과 일치한다.
`python scripts/verification/verify_java_execution_trace.py`가 소스 각 줄과 모든 출력 행을
`frontend/src/streamTrace.json`과 비교한다. 기존 10개 실행 사례도 통과했다.

코드 실행 흐름 또는 advanced-stream에서 map(2) 다음 기록을 예측하고 first와 all을 비교한다.
표시 줄은 출력문이다. terminal은 호출 직전 표식이고 result는 인수 평가를 마친 후의 출력이다.
브라우저에서는 기록을 재생한다. 임의 입력 실행, 점수 저장, 학습 효과 측정은 없다.
React 14개 파일 100개 테스트와 npm run build 통과. 원격 CI는 PR에서 별도 확인한다.
