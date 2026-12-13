# Stream 실행 관찰

2026-12-14: OpenJDK 21.0.12.1 격리 컨테이너에서 저장소 예제와 동일한 로직을 재작성하여 javac 및 세 모드 실행 성공. 원본 파일 자체의 바이트 동일성은 검증하지 않음.

| 모드 | 관찰된 순서 | 결과 |
|---|---|---|
| first | ready, terminal, filter(1)=false, filter(2)=true, map(2)=20 | 20 |
| all | ready, terminal, filter(1)=false, filter(2)=true, map(2)=20, filter(3)=false, filter(4)=true, map(4)=40, filter(5)=false | [20, 40] |
| loop | terminal, filter(1)=false, filter(2)=true, map(2)=20 | 20 |

ready 이전에는 filter/map 호출 없음. findFirst는 이 순차 스트림에서 첫 결과 이후 중단. 병렬 스트림의 호출 순서나 성능을 보장하지 않음. 일반 반복문도 조기 반환 가능. 시간 측정 없음.

다음: 원본 소스 그대로 실행하는 재현 테스트, React 단계별 표시 및 예측 문제, 기존 메뉴 연동, CI 회귀 검증. Main/DB/AI 변경 없음. #56~58 기존 CI 성공 확인, 신규 브랜치 CI 미확인.
