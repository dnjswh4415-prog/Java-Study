# V1 진단 문항·연습 연결 검토표

## 범위와 상태

- 작성 기준: 2026-12-04, 정식 로드맵 V1. 기존 진단 12문항에 개념별 독립 작성 시나리오 1개씩을 추가해 24문항입니다. 연습은 기존 15문항 그대로입니다.
- '독립 작성'은 선택지만 섞은 복제 문항이 아니라는 뜻입니다. 통계적 독립성·동일 난이도·측정 타당성·학습 효과를 검증했다는 뜻이 아닙니다. 전문가의 내용 검토와 사용자 PC 실사용 검증은 아직 필요합니다.
- 기존 문항·답안 키·연습 연결은 변경하지 않습니다. 새 문항은 기존 짝 문항과 같은 태그·연습 링크를 사용합니다. 과거 세션의 답·채점·해설·개념 라벨을 덮어쓰지 않습니다.
- 아래 분류는 직접 작성한 내용 검토입니다. '동일 개념'도 진단 오답을 정확히 교정하거나 학습 효과가 검증됐다는 뜻은 아닙니다.

## 개념별 검토

| 개념 | 기존 / 신규 진단 ID | 신규 문항의 정답·전제 | 연습 ID / 연결 분류 | 남은 내용 보완 |
| --- | --- | --- | --- | --- |
| 리소스 종료 | 111 / 115 | 2번. 정상 생성·정상 종료 전제에서 B→A 역순 close | 104 체크 예외 / 인접 | 리소스 종료 순서를 직접 다루는 연습 없음 |
| 문자열 내용 비교 | 112 / 116 | 4번. 각각 new한 String은 참조가 다르고 내용은 같음 | 105 equals/hashCode / 인접 | String의 참조·내용 비교를 직접 연습할 문제 없음 |
| 수정 불가 리스트·원소 | 113 / 117 | 1번. 리스트가 아닌 StringBuilder의 상태 변경으로 AB | 103 List.of add / 동일 | 구조 수정 금지와 원소 가변성의 차이를 추가 연습할 수 있음 |
| 인터페이스·테스트 대역 | 114 / 118 | 3번. Mailer 계약을 구현한 호출 기록용 대역 전달 | 102 구현 분리 / 동일 | 테스트 대역 코드 작성형은 아직 없음 |
| 경로 변수 바인딩 | 211 / 215 | 2번. 명시적 이름으로 경로 42를 받고 쿼리 99와 구분 | 202 REST 컨트롤러 / 인접 | PathVariable과 RequestParam을 직접 비교하는 연습 없음 |
| 생성자 DI | 212 / 216 | 4번. 대역을 생성자로 전달, final은 생성자에서 초기화 가능 | 201 생성자 주입 / 동일 | 컨테이너 밖 일반 Java 생성도 가능한 점을 확인 |
| DTO 검증 | 213 / 217 | 1번. Bean Validation 설정 및 Valid 전제에서 공백 문자열은 NotBlank 위반 | 204 입력 검증 / 동일 | 구체 HTTP 응답 형태는 별도 설정에 좌우되므로 단정하지 않음 |
| 서비스 트랜잭션 | 214 / 218 | 3번. 외부 프록시 호출·동일 DB 트랜잭션·기본 규칙·RuntimeException 전파 전제 | 203 업무 경계 / 동일 | 외부 API 취소나 checked exception의 자동 롤백으로 일반화하지 않음 |
| COUNT·NULL | 311 / 315 | 2번. 세 행의 COUNT(*)=3, NULL 제외 COUNT(amount)=2 | 305 HAVING / 인접 | COUNT와 NULL의 차이를 직접 묻는 연습 없음 |
| HAVING | 312 / 316 | 4번. 집계 이후 합계가 1000을 초과한 그룹 필터 | 305 HAVING / 동일 | WHERE와 집계 이후 조건을 구분 |
| 외래 키 | 313 / 317 | 1번. 즉시 검사·비NULL 9·참조 대상 없음 전제에서 거부 | 301 기본 키 / 인접 | 외래 키 위반/NULL/삭제 정책 연습 없음 |
| 인덱스 비용 | 314 / 318 | 3번. 실행 계획·조회 이득·쓰기 및 저장 비용을 함께 평가 | 302 인덱스 / 동일 | 특정 인덱스의 실측 성능을 검증한 것은 아님 |

**요약:** 12개 개념 중 동일 개념 연결 7개, 인접 개념 연결 5개입니다. 진단/결과 화면은 '관련 연습(동일 개념 보장 아님)'으로 안내합니다. 인접 링크를 같은 개념의 처방이라고 해석하지 않습니다. 다음 콘텐츠 PR에서는 인접 연결 5개에 대응하는 전용 연습 추가를 검토합니다.

## 근거와 확인 범위

다음은 작성 시 참고한 공식 문서입니다. 출처 링크는 문항 내용의 편집 참고 자료이지 AI 답변을 검증하는 RAG가 아닙니다. `question_meta.source_url`은 확인한 일부 자료에만 기록했고, NULL은 출처 대조 완료라는 표시가 아닙니다.

- [Oracle try-with-resources](https://docs.oracle.com/javase/tutorial/essential/exceptions/tryResourceClose.html): 역순 close. JDK 8용 튜토리얼임을 명시하며 Java 21 실행 예제로 보완합니다.
- [Java 21 List API](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/List.html): 수정 불가 리스트와 가변 원소의 구분.
- [Spring MVC request mapping](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-requestmapping.html): 명시적 경로 변수 이름·타입 바인딩. 버전 미고정 문서이며 프로젝트 의존성에서 실행 예제를 테스트합니다.
- [Spring MVC validation](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html): Valid와 DTO 제약 검사, 서명에 따른 예외 처리 차이. 문서의 모든 버전별 동작을 검증한 것은 아닙니다.
- [Spring rollback rules](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html): 기본 RuntimeException 롤백 규칙. 테스트의 TransactionTemplate 예제는 동일 DB 트랜잭션의 롤백을 확인하며 모든 프록시 설정을 검증하지는 않습니다.
- [PostgreSQL 17 aggregate functions](https://www.postgresql.org/docs/17/functions-aggregate.html): COUNT(*)와 COUNT(expression)의 NULL 처리.
- [PostgreSQL 17 constraints](https://www.postgresql.org/docs/17/ddl-constraints.html): 참조 대상이 없는 비NULL 외래 키의 제약 위반.
- [PostgreSQL 17 indexes introduction](https://www.postgresql.org/docs/17/indexes-intro.html): 실행 계획에 따른 사용 여부와 동기화 비용.

문자열 비교·인터페이스 대역·일반 생성자 구성·HAVING은 실행 예제와 내부 검토를 추가했으며, 위 목록이 모든 문항을 출처별로 독립 검증했다는 뜻은 아닙니다. SQL 실행 예제는 H2에서만 테스트하므로 PostgreSQL 실행 시험으로 표시하지 않습니다.

## 자동 검증의 역할

- `DiagnosticVariantsTest`: 개념당 2개·서로 다른 문제 본문, 8회 노출 순환, 불균등한 기존 이력, 재노출 횟수 스냅샷, 진단 문제의 연습 API 차단.
- `DiagnosticVariantsUpgradeTest`: 이전 DB 스키마에서 업그레이드·두 번 재시작해 과거 기록과 기존 문항을 보존하고 중복 생성하지 않음. 과거 노출 횟수는 NULL 유지.
- `DiagnosticVariantContentTest`: 신규 답안 위치·선택지 중복 점검, Java 리소스/문자열/리스트/대역 실행, MVC 경로 바인딩/입력 검증, H2 집계/외래 키/롤백 예제.
- `src/test/js/v1-learning.test.cjs`: 이전 회차 링크 재열람과 첫 노출·재노출·알 수 없음의 화면 표시를 구분. 실제 브라우저·사용자 PC 전체 사용 시험은 아님。

테스트 파일을 작성했다는 사실과 테스트가 실행·통과했다는 사실은 구분합니다. 해당 PR의 Java 21 CI 결과를 별도로 확인해야 합니다. 사용자 PC에서는 앱을 완전히 종료하고 `study-coach-db.mv.db`를 백업한 뒤 [PC 점검표](PC_CHECKLIST.md)를 따릅니다. 인증 없는 앱은 인터넷에 공개하지 않습니다.
