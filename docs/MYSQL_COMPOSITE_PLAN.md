# 같은 결과를 돌려주는 네 가지 실행 계획

실행 흐름 목차에서 복합 인덱스 실험을 선택한다. 세 행을 가진 stock의 인덱스 열 순서는 category, quantity다. 각 조건에서 type을 예측한 다음 possible_keys와 key를 확인한다. 이어서 별도로 실행한 SELECT의 결과를 비교한다.

| 조건 | MySQL 8.4.6의 type | 선택한 키 | 반환 ID |
| --- | --- | --- | --- |
| 분류 A | ref | idx_category_quantity | 1, 2 |
| 분류 A와 수량 5 이상 | range | idx_category_quantity | 1, 2 |
| 수량 5 이상 | index | idx_category_quantity | 1, 2 |
| 분류 A와 수량 5 이상, 인덱스 제외 | ALL | NULL | 1, 2 |

세 번째는 인덱스 전체를 훑는 계획이다. 네 번째는 IGNORE INDEX로 비교했으며 실제 인덱스를 삭제하지 않는다. 이 데이터에서 출력이 같아도 조건은 다르다. 수량 6인 B 상품을 추가하는 응용 문제에서는 세 번째 결과만 달라진다. 화면의 키 순서는 설명용이고 실제 페이지 배치와 소요 시간은 측정하지 않았다.

## 검증

전용 일회용 MySQL 8.4.6에 labs/mysql-course/init.sql을 적용했다. 로컬 디스크 제약으로 공식 이미지의 검증된 레이어를 합쳐 사용했다. MysqlRealTest에서 네 EXPLAIN과 네 SELECT를 실행해 화면 데이터와 대조했다. MySQL 검사 13건과 별도 MySQL JPA 검사 1건 통과. React 128건, 프런트엔드 빌드, Maven 패키징, 임시 H2와 Chromium 390px의 재생 화면 검사 통과. CI는 기존 공식 이미지로 실행한다.
