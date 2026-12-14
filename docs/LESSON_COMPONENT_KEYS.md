# 교재 화면의 React 키 충돌

Java 시각화, 자료구조, 응용 문제와 Spring·MySQL 시각화 및 심화 교재가 같은 부모 아래 같은 단원 ID를 키로 사용했다.
시각화와 응용 문제 키에 각 역할을 붙여 서로 구분하면서 단원 전환 시 초기화는 유지한다.

수정 전 전체 React 테스트에서 중복 키 경고 20건. LessonIdentity.test.tsx는 수정 전 실패했다.
수정 후 npm test 102건 통과, 중복 키 경고 0건, npm run build 성공.
