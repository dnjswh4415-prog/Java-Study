# 요청 두 건과 카운터 한 번의 증가

코드 실행 흐름과 Java advanced-concurrency에서 B가 쓰기 직전 두 결과를 예측한다.
CounterDemo의 두 작업은 실제 스레드에서 실행한다. 래치가 A 읽기 → B 읽기 → A 쓰기 → B 쓰기를 강제한다.
split에서 volatile을 사용해도 B의 지역 변수는 바뀌지 않는다. atomic의 old는 관찰용이며 증가 연산에 쓰지 않는다.
공유 값은 위 순서에서 로그로 확인한 값이다. 화면은 두 실행 기록을 나란히 재생한다.
서버 두 대의 재고 예시는 응용 질문이며 SQL은 실행하지 않는다.

JDK 21에서 python scripts/verification/verify_java_execution_trace.py 통과(기존 13개와 신규 2개).
두 모드 각 20회 추가 실행도 저장된 모든 행과 일치했다. npm test 101개 통과, npm run build 성공.
기존 교재의 React key 중복 경고는 후속 수정 대상으로 남겼다. 학습 점수나 사용자 입력을 저장하지 않는다.
