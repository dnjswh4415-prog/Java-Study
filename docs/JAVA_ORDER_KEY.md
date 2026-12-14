# 주문 상태를 바꾼 뒤 HashMap 조회 실패 진단

실행 흐름 목차의 **주문 조회 오류**에서 같은 주문 객체를 다시 조회할 때의 결과를 예측한다. 키에 쓰는 필드와 변경되는 필드를 분리하고, 참조에 final을 붙이는 것만으로 무엇이 달라지는지도 확인한다.

## 재현

JDK 21로 labs/java-execution-trace에서 아래 명령을 실행한다. 출력은 주문 상태, 키의 hashCode(), 맵 크기, 조회한 수량 순서다.

```sh
java OrderKeyDemo.java mutable
java OrderKeyDemo.java id
```

| 키 | 접수 | 결제 |
| --- | --- | --- |
| 주문 객체 | 1 / 218 / 1 / 3 | 2 / 219 / 1 / null |
| 주문 ID | 1 / 7 / 1 / 3 | 2 / 7 / 1 / 3 |

고정 예제에서 관찰한 결과다. [Map의 키 계약](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Map.html)에 따르면 키가 맵에 있는 동안 동등성에 영향을 주는 변경을 하면 동작이 명세되지 않는다. 내부 버킷 번호나 보편적인 반환값을 이 출력에서 추론하지 않는다.

응용 문제에서는 주문 번호가 상점 안에서만 고유하다. 두 식별자를 묶은 경우를 선택한 뒤 동등성 및 해시 충돌 인출 시험으로 이동할 수 있다. 선택 자체는 점수나 구현 능력의 증거로 저장하지 않는다.

## 검증

루트에서 python scripts/verification/verify_java_execution_trace.py로 실제 소스와 화면 기록 두 가지의 일치를 확인했다. React 전체 118건 통과 후 테스트 코드의 타입 오류를 수정하고 해당 검사와 TypeScript·Vite 빌드, Maven 패키징을 통과했다.
실제 Spring과 일회용 H2를 띄운 Chromium 검사에서 390px 폭으로 주문 조회와 람다의 예측·수정·단원 이동을 확인했다.
