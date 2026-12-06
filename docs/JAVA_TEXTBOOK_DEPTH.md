# 2순위 — Java 개념서 심화 1차
기존 Java 26개 전 단원에 교재 심화 블록을 추가. 단원마다 내부 동작과 선택 기준, 실제 Java 21 실행 예제 한 개, 난이도별 3문항(기초 원리·AI 코드 디버깅·새로운 실무 요구사항) 제공. 총 26개 예제와 78개 자기 점검 문항. 현재 답변을 먼저 작성한 뒤 참고 설명을 펼친다. 작성 중 답변은 화면 임시 상태이며 저장/자동 채점하지 않는다. 기존 코딩 문제, 인출, 읽기 기록, 단원/문제 버전을 변경하지 않는다. `python scripts/verification/check_java_depth.py`로 JSON의 동일 예제를 컴파일·실행하고 출력과 카탈로그 단원 커버리지를 검사한다. 동시성 및 메모리 설명은 Java 21에 한정; 작은 예제 실행이 모든 경쟁 조건이나 물리 메모리 배치를 입증하지 않는다. 교재의 모든 개념 사실성·전문가 리뷰·학습 효과는 별도 검증 필요.
참조: https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html , https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/HashMap.html , https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/stream/package-summary.html , https://docs.oracle.com/en/java/javase/21/core/virtual-threads.html 및 각 기존 단원 공식 링크.
다음: Spring·MySQL 교재 심화, 난이도별 실행형 변형 문제, 독립 평가.

## 2차 확장
Spring 10개, MySQL 11개, H2 2개 단원에도 내부 동작·기술 선택/대안·기존 실습에서 확인할 실험·난이도별 3문항을 추가했다. 49개 전 단원, 147개 자기 점검 문항(26 Java 예제 + 23 백엔드 실험 연결). Spring/MySQL/H2의 설명 문항은 실행형 자동 채점이 아니며 기존 단원 실습과 별도 연결된다. 위 스크립트는 23개 백엔드 단원의 정확한 카탈로그 매핑을 확인하지만 문장별 의미 정확성이나 학습 효과를 증명하지 않는다. 이전 자동 채점 및 단원 기록을 유지한다.
