# 일반 조회와 잠금 조회

MySQL index, transaction, locking 단원에서 동일한 행에 두 연결로 접근한 결과를 비교한다.
일회용 MySQL 8.4.6의 course_lab에서 MysqlRealTest.reproduceLockReplay가 실행한 SQL과 결과를 JSON과 대조한다.
EXPLAIN의 key는 PRIMARY였다. 이 값만으로 실제 실행 시간이나 전체 잠금 범위를 알 수 없다.

A는 재고를 5에서 3으로 수정하고 커밋하지 않았다. A는 3, 반복 읽기 격리 수준의 B는 일반 조회에서 5를 읽었다.
B의 FOR UPDATE NOWAIT는 오류 3572를 냈고 A의 롤백 후 같은 쿼리는 5를 반환했다. B도 롤백한다.
이 과정은 고정된 JDBC 테스트이며 화면은 재생만 한다. 기존 학습 DB에 연결하지 않는다.

CI와 같은 MYSQL_SMOKE=true MYSQL_COURSE_ENABLED=true 조건에서 MysqlRealTest, MysqlMutationRealTest,
MysqlPlanRealTest, MysqlLoadRealTest 합계 12건 통과. 로컬에서는 초기화 SQL을 읽기 전용으로 복사한
임시 MySQL 이미지로 실험 후 전용 컨테이너 및 볼륨을 정리했다. React 106건과 빌드 통과.
