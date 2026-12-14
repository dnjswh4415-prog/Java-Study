# 람다의 값과 객체 참조

코드 실행 흐름의 람다 캡처 또는 advanced-functional에서 할인 기준을 바꿔 본다.
학습자는 먼저 컴파일 여부를 판단하고 오류 위치와 원인을 구분한다.
그 뒤 필드를 변경한 코드에서 두 조건식의 결과를 예측하고 주문 시점의 정책 보존 방식을 고른다.

python scripts/verification/verify_java_execution_trace.py는 임시 디렉터리에 고정 예제의
지역 변수 재대입 변형을 쓰고 javac -XDrawDiagnostics의 종료 코드와 진단을 검사한다.
JDK 21은 14행의 재대입 때문에 11행의 캡처를 거절했다.
원본에서는 가격 15에 대해 변경 전 true, true와 변경 후 true, false를 관찰했다.
다른 스레드에서 정책 변경이 보인다는 의미는 없다. 화면은 저장된 기록을 재생한다.
React 113건과 npm run build 통과. 실행 기록 검사에서 기존 예제와 새 변형을 함께 검증했다.
